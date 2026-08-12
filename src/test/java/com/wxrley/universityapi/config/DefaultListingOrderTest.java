package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Prova que toda listagem paginada executa com a ordenação default que seu service aplica quando o cliente
 * não informa {@code sort} — {@code name} nos recursos de pessoa e de organização, {@code cardNumber} na
 * carteira, {@code username} no usuário.
 *
 * Sem este teste a propriedade default fica sem rede: os {@code *ControllerTest} mockam o service e os
 * {@code *ServiceTest} mockam o repositório, então o nome nunca é resolvido contra a entidade. Um nome
 * inexistente só apareceria em produção, como {@code PropertyReferenceException} traduzida em 400 — em
 * TODA listagem daquele recurso. Aqui a requisição atravessa controller, service e repositório reais, então
 * o nome errado derruba o teste; e por passar pela rota, nenhuma constante é duplicada do código de produção.
 *
 * Token de ADMIN porque {@code /users} é ADMIN-only e os demais aceitam qualquer papel autenticado.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class DefaultListingOrderTest {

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
        User user = userRepository.findByUsername("listing_admin").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("listing_admin");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.ADMIN);
            return userRepository.save(newUser);
        });
        adminToken = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
    }

    @ParameterizedTest(name = "GET {0}")
    @ValueSource(strings = {
            "/universities",
            "/departments",
            "/teachers",
            "/employees",
            "/students",
            "/student-cards",
            "/users"
    })
    void listing_ShouldExecuteWithItsDefaultSort(String path) {
        client.get().uri(path)
                .headers(headers -> headers.setBearerAuth(adminToken))
                .exchange()
                .expectStatus().isOk();
    }
}
