package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prova, com um servidor HTTP real ({@code RANDOM_PORT}), que {@code server.forward-headers-strategy=framework}
 * (perfil {@code container}, {@link ApiAuthorizationTest} não o ativa) faz o {@code Location} do POST 201
 * refletir o host/porta/protocolo que o proxy reverso reporta via {@code X-Forwarded-Host}/{@code -Proto}, em
 * vez da conexão real recebida pelo Tomcat embutido — o cenário de {@code nginx.conf}/{@code app-ingress.yaml}
 * atrás de um proxy.
 *
 * A property é ligada só nesta classe ({@code @SpringBootTest(properties = ...)}), não no perfil {@code test}
 * inteiro: fora de um deploy containerizado a aplicação não fica atrás de proxy algum.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.forward-headers-strategy=framework")
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class ForwardedHeadersTest {

    @Autowired
    private RestTestClient client;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String adminToken;

    @BeforeEach
    void setUp() {
        universityRepository.deleteAll();

        User user = userRepository.findByUsername("forwarded_admin").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("forwarded_admin");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.ADMIN);
            return userRepository.save(newUser);
        });
        adminToken = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
    }

    // Devolve o Location do 201, que é o objeto de estudo dos três cenários; o próprio 201 é conferido
    // aqui porque é idêntico nos três e não é o que nenhum deles investiga.
    private String createUniversityAndGetLocation(HttpHeaders extraHeaders) {
        String body = """
                {
                    "name": "Forwarded Headers University",
                    "acronym": "FHU",
                    "universityType": "PUBLIC"
                }
                """;

        return client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> {
                    headers.setBearerAuth(adminToken);
                    headers.addAll(extraHeaders);
                })
                .body(body)
                .exchange()
                .expectStatus().isCreated()
                .returnResult(String.class)
                .getResponseHeaders()
                .getLocation()
                .toString();
    }

    @Test
    void location_ShouldReflectRealConnection_WhenNoForwardedHeadersPresent() {
        String location = createUniversityAndGetLocation(new HttpHeaders());

        // Sem proxy simulado: o host/porta são os da própria conexão de teste (localhost:<RANDOM_PORT>).
        assertTrue(location.startsWith("http://localhost:") && location.contains("/universities/"),
                "Unexpected Location: " + location);
    }

    @Test
    void location_ShouldReflectForwardedHeaders_WhenBehindReverseProxy() {
        // Simula exatamente o que nginx.conf/app-ingress.yaml mandam hoje: X-Forwarded-Host já traz a porta
        // embutida (":8443"), sem X-Forwarded-Port separado — a porta não-padrão vem inteira de dentro do
        // próprio Host, como o header Host do HTTP sempre carrega quando a porta não é a default do scheme.
        HttpHeaders forwarded = new HttpHeaders();
        forwarded.add("X-Forwarded-Proto", "https");
        forwarded.add("X-Forwarded-Host", "university-api.example.com:8443");

        String location = createUniversityAndGetLocation(forwarded);

        assertTrue(location.startsWith("https://university-api.example.com:8443/universities/"),
                "Location did not reflect the X-Forwarded-* headers: " + location);
    }

    @Test
    void location_ShouldBreakPort_WhenForwardedPortDivergesFromHost() {
        // Documenta por que nginx.conf NÃO manda X-Forwarded-Port: se presente, ele sobrescreve a porta que
        // já veio certa de dentro de X-Forwarded-Host. No Docker Compose isso é exatamente o que aconteceria
        // com X-Forwarded-Port: $server_port — $server_port é a porta INTERNA do nginx (80), não a porta
        // pública mapeada pelo Docker (8080), porque o NAT host:container é opaco para o processo nginx.
        HttpHeaders forwarded = new HttpHeaders();
        forwarded.add("X-Forwarded-Proto", "http");
        forwarded.add("X-Forwarded-Host", "localhost:8080");
        forwarded.add("X-Forwarded-Port", "80");

        String location = createUniversityAndGetLocation(forwarded);

        // A porta 8080 do Host se perde: X-Forwarded-Port (80, a padrão do http) prevalece e some da URL.
        assertTrue(location.startsWith("http://localhost/universities/"),
                "Expected the diverging port to break Location (proof of why X-Forwarded-Port is not " +
                        "sent in Docker): " + location);
    }
}
