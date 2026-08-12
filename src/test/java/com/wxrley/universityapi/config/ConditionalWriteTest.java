package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;
import java.util.stream.Stream;

/**
 * Prova que TODA escrita sobre um recurso versionado exige o {@code If-Match} — os sete {@code PUT} e os
 * sete {@code DELETE} —, recusando com 428 quem não o envia.
 *
 * A regra de verdade da API não é o mecanismo (esse vive no {@code ETagUtils} e é testado lá), e sim a
 * fiação: basta um controller esquecer o {@code ETagUtils.required} para aquela rota voltar em silêncio ao
 * last-write-wins, com a suíte inteira verde e o Swagger prometendo uma pré-condição que não existe. Aqui a
 * requisição atravessa a rota real, então a rota esquecida responde 404 ou 400 em vez de 428 e derruba o
 * teste. É a mesma rede do {@code DefaultListingOrderTest}, para o mesmo tipo de risco.
 *
 * O id é sempre inexistente de propósito: se o 428 não viesse primeiro, a resposta seria 404 — ou seja, o
 * teste falha justamente por deixar de provar o que se propõe. Os corpos dos PUT, ao contrário, são válidos,
 * porque o {@code @Valid} responde antes da pré-condição; um caso à parte fixa essa ordem.
 *
 * Token de ADMIN porque toda escrita exige esse papel; sem ele a resposta seria 403 e o teste não alcançaria
 * a pré-condição.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class ConditionalWriteTest {

    @Autowired
    private RestTestClient client;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String adminToken;

    // @SpringBootTest não é transacional: cria o usuário só na primeira vez e reusa nas demais.
    @BeforeEach
    void setUp() {
        User user = userRepository.findByUsername("conditional_admin").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("conditional_admin");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.ADMIN);
            return userRepository.save(newUser);
        });
        adminToken = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
    }

    // Corpo válido de cada PUT, para o @Valid não responder antes da pré-condição — ver
    // put_ShouldReturn400_BeforeThePrecondition_WhenTheBodyIsAlsoInvalid. Os ids referenciados não precisam
    // existir: o 404 da FK viria do service, depois do 428.
    private static Stream<Arguments> validPutBodies() {
        return Stream.of(
                Arguments.of("/universities", """
                        {"name": "University of Sao Paulo", "acronym": "USP", "universityType": "PUBLIC"}"""),
                Arguments.of("/departments", """
                        {"name": "Computer Science", "acronym": "CS", "academicUnit": "Institute of Mathematics",
                         "contactEmail": "cs@usp.br", "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"}"""),
                Arguments.of("/teachers", """
                        {"name": "Ana Souza", "documentNumber": "52998224725", "institutionalEmail": "ana@usp.br",
                         "academicDegree": "DOCTORATE", "workSchedule": "FORTY_HOURS",
                         "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"}"""),
                Arguments.of("/employees", """
                        {"name": "Paulo Mendes", "documentNumber": "52998224725", "institutionalEmail": "paulo@usp.br",
                         "position": "IT_ANALYST", "contractType": "PERMANENT",
                         "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"}"""),
                Arguments.of("/students", """
                        {"name": "Carla Lima", "birthDate": "2000-05-10", "documentNumber": "52998224725",
                         "registrationNumber": "2024001", "institutionalEmail": "carla@usp.br",
                         "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"}"""),
                Arguments.of("/student-cards", """
                        {"cardNumber": "CARD-0001", "issueDate": "2024-03-01", "expiryDate": "2028-03-01",
                         "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"}"""),
                Arguments.of("/users", """
                        {"username": "conditional_probe", "role": "USER"}""")
        );
    }

    @ParameterizedTest(name = "PUT {0}/'{'id'}'")
    @MethodSource("validPutBodies")
    void put_ShouldReturn428_WhenIfMatchIsMissing(String path, String validBody) {
        client.put().uri(path + "/{id}", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(adminToken))
                .body(validBody)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.PRECONDITION_REQUIRED);
    }

    @Test
    void put_ShouldReturn400_BeforeThePrecondition_WhenTheBodyIsAlsoInvalid() {
        // Ordem deliberada, e não acidente: o @Valid é resolvido pelo Spring na montagem dos argumentos,
        // antes de o corpo do método rodar — e é lá que o If-Match é cobrado. Uma requisição com os dois
        // problemas recebe 400. Inverter isso exigiria um interceptor, que afastaria a regra do controller
        // onde ela está documentada; fixar aqui evita que a ordem mude sem querer.
        client.put().uri("/universities/{id}", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(adminToken))
                .body("{}")
                .exchange()
                .expectStatus().isBadRequest();
    }

    @ParameterizedTest(name = "DELETE {0}/'{'id'}'")
    @ValueSource(strings = {
            "/universities",
            "/departments",
            "/teachers",
            "/employees",
            "/students",
            "/student-cards",
            "/users"
    })
    void delete_ShouldReturn428_WhenIfMatchIsMissing(String path) {
        client.delete().uri(path + "/{id}", UUID.randomUUID())
                .headers(headers -> headers.setBearerAuth(adminToken))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.PRECONDITION_REQUIRED);
    }

    @ParameterizedTest(name = "{0} needs no precondition")
    @ValueSource(strings = {
            "/employees/{employeeId}/teachers/{teacherId}",
            "/employees/{employeeId}/students/{studentId}"
    })
    void associationDelete_ShouldNotRequireIfMatch(String path) {
        // As link entities não têm versão própria, então não há pré-condição a cobrar: a rota chega ao
        // service e para no 404 do par inexistente. Fixar isso impede que a regra vaze para cá por engano.
        client.delete().uri(path, UUID.randomUUID(), UUID.randomUUID())
                .headers(headers -> headers.setBearerAuth(adminToken))
                .exchange()
                .expectStatus().isNotFound();
    }
}
