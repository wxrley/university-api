package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica a exposição e a segurança dos endpoints de observabilidade do Actuator: health e os
 * grupos liveness/readiness (probes do Kubernetes) e info são públicos; prometheus exige ADMIN
 * (anônimo 401, USER 403, ADMIN 200 com métricas); metrics não é exposto (404 mesmo para ADMIN).
 * Sobe o contexto completo com servidor web real para exercitar a SecurityFilterChain de produção
 * — e não a TestSecurityConfig dos slices.
 *
 * {@code @AutoConfigureMetrics} reativa o registry de métricas no perfil de teste (o Spring
 * Boot desliga o export de métricas nos testes por padrão), para que /actuator/prometheus sirva
 * dados ao ADMIN; {@code @AutoConfigureRestTestClient} injeta o {@link RestTestClient}, que aqui
 * resolve para um cliente HTTP contra a porta real. A autenticação usa um JWT real: o
 * JwtAuthenticationFilter recarrega o UserDetails do banco, então os usuários precisam estar
 * persistidos (um token sintético não bastaria).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMetrics
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class ActuatorEndpointsTest {

    @Autowired
    private RestTestClient client;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String userToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        userToken = tokenFor("obs_user", UserRole.USER);
        adminToken = tokenFor("obs_admin", UserRole.ADMIN);
    }

    // @SpringBootTest não é transacional: cria o usuário só na primeira vez e reusa nas demais.
    private String tokenFor(String username, UserRole role) {
        User user = userRepository.findByUsername(username).orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername(username);
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(role);
            return userRepository.save(newUser);
        });
        return jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
    }

    private RestTestClient.ResponseSpec get(String path, String token) {
        return client.get().uri(path)
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                })
                .exchange();
    }

    @Test
    void health_ShouldBePublicAndUp() {
        get("/actuator/health", null)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void livenessProbe_ShouldBePublicAndUp() {
        get("/actuator/health/liveness", null)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void readinessProbe_ShouldBePublicAndUp() {
        get("/actuator/health/readiness", null)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void info_ShouldBePublic() {
        get("/actuator/info", null)
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(body -> assertNotNull(body));
    }

    @Test
    void prometheus_ShouldRejectAnonymous() {
        get("/actuator/prometheus", null).expectStatus().isUnauthorized();
    }

    @Test
    void prometheus_ShouldRejectUser() {
        get("/actuator/prometheus", userToken).expectStatus().isForbidden();
    }

    @Test
    void prometheus_ShouldServeMetricsToAdmin() {
        get("/actuator/prometheus", adminToken)
                .expectStatus().isOk()
                // Corpo no formato de exposição do Prometheus/OpenMetrics (linhas # HELP / métricas da
                // JVM) — texto, não JSON, então a asserção é sobre a string bruta.
                .expectBody(String.class)
                .value(body -> {
                    assertNotNull(body);
                    assertTrue(body.contains("# HELP") || body.contains("jvm_"));
                });
    }

    @Test
    void metrics_ShouldReturn404_EvenForAdmin() {
        // Pina a allowlist exposure.include=health,info,prometheus: o endpoint metrics fica de fora
        // de propósito, então nem o ADMIN o encontra — se alguém o adicionar à exposure, este teste acusa.
        get("/actuator/metrics", adminToken).expectStatus().isNotFound();
    }
}
