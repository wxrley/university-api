package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Prova a matriz de autorização do {@link com.wxrley.universityapi.security.SecurityConfig} de
 * PRODUÇÃO sobre os endpoints de negócio — o que os {@code *ControllerTest} (slice, com a
 * TestSecurityConfig permitAll) não exercitam. Sobe o contexto completo com servidor web real e JWT
 * real (o JwtAuthenticationFilter recarrega o UserDetails do banco, então os usuários precisam estar
 * persistidos), no mesmo padrão do {@link ActuatorEndpointsTest} (que cobre o slice do Actuator).
 *
 * Convenção do Spring Security exercitada aqui: anônimo num endpoint protegido -> 401 (entry point);
 * autenticado com papel insuficiente -> 403 (access denied); papel correto -> a requisição alcança o
 * controller (então um 400/404 de negócio já prova que a autorização passou). Inclui o caso de
 * PRECEDÊNCIA de matcher: {@code /users/**} é ADMIN-only mesmo em GET, pois sua regra vem antes da
 * regra genérica {@code GET /**} (USER ou ADMIN).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class ApiAuthorizationTest {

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
        userToken = tokenFor("authz_user", UserRole.USER);
        adminToken = tokenFor("authz_admin", UserRole.ADMIN);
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

    private RestTestClient.ResponseSpec send(HttpMethod method, String path, String token, String body) {
        RestTestClient.RequestBodySpec request = client.method(method).uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                });
        RestTestClient.RequestHeadersSpec<?> spec = (body != null) ? request.body(body) : request;
        return spec.exchange();
    }

    // Extrai o status como valor, para os casos que afirmam o que ele NÃO e — o expectStatus() só
    // compara por igualdade, e prender aqui um status concreto contrariaria o propósito do teste.
    private HttpStatus status(HttpMethod method, String path, String token, String body) {
        return HttpStatus.valueOf(send(method, path, token, body).returnResult(String.class).getStatus().value());
    }

    // --- Revogação de token por versão de credencial (troca de senha) ---

    @Test
    void tokenWithStaleCredentialVersion_ShouldBeRejected_With401() {
        // Usuário dedicado, para não interferir nos tokens reusados pelos outros testes.
        User user = userRepository.findByUsername("authz_revoke").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("authz_revoke");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.USER);
            return userRepository.save(newUser);
        });

        // Token emitido com a versão de credencial atual: aceito.
        String token = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
        send(HttpMethod.GET, "/universities", token, null).expectStatus().isOk();

        // Simula a troca de senha incrementando a versão de credencial.
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        // O token antigo ficou defasado -> o filtro o rejeita -> 401.
        send(HttpMethod.GET, "/universities", token, null).expectStatus().isUnauthorized();
    }

    // --- Reavaliação de papel: o papel não viaja no token ---

    @Test
    void demotedAdminToken_ShouldLoseWriteAccess_ButKeepReading() {
        User user = userRepository.findByUsername("authz_demote").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("authz_demote");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.ADMIN);
            return userRepository.save(newUser);
        });

        String token = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());

        // Como ADMIN, a escrita chega ao controller (o 400 do corpo vazio prova que a autorização passou).
        send(HttpMethod.POST, "/universities", token, "{}").expectStatus().isBadRequest();

        // Rebaixamento no banco, sem tocar no token e sem incrementar a versão de credencial — só a troca de
        // senha faz isso. O papel não está no token: quem o resolve é o filtro, recarregando o UserDetails.
        user.setRole(UserRole.USER);
        userRepository.save(user);

        // Mesmo token: a escrita passa a ser barrada...
        send(HttpMethod.POST, "/universities", token, "{}").expectStatus().isForbidden();
        // ...e a leitura continua, provando que o token segue válido — o que mudou foi só o papel.
        send(HttpMethod.GET, "/universities", token, null).expectStatus().isOk();
    }

    // --- Revogação de token por identidade (username liberado e reassumido por outro usuário) ---

    @Test
    void tokenOfRemovedUser_ShouldBeRejected_WhenUsernameIsReused_With401() {
        User original = new User();
        original.setUsername("authz_reuse");
        original.setPassword(passwordEncoder.encode("Password@12345"));
        original.setRole(UserRole.USER);
        original = userRepository.save(original);

        // Token emitido para o usuário original: aceito.
        String token = jwtUtil.generateToken(original, original.getTokenVersion(), original.getId());
        send(HttpMethod.GET, "/universities", token, null).expectStatus().isOk();

        // O usuário é removido e outro assume o mesmo username, nascendo com a mesma versão de credencial.
        userRepository.delete(original);
        User replacement = new User();
        replacement.setUsername("authz_reuse");
        replacement.setPassword(passwordEncoder.encode("Password@12345"));
        replacement.setRole(UserRole.USER);
        userRepository.save(replacement);

        // Subject e versão de credencial bateriam; o id gravado no token é de outro usuário -> 401.
        send(HttpMethod.GET, "/universities", token, null).expectStatus().isUnauthorized();
    }

    // --- /auth/** é público (não exige autenticação) ---

    @Test
    void authLogin_ShouldBePublic() {
        // Corpo vazio -> 400 de validação; o ponto é que a autorização NÃO bloqueou (sem 401/403).
        HttpStatus status = status(HttpMethod.POST, "/auth/login", null, "{}");

        assertNotEquals(HttpStatus.UNAUTHORIZED, status);
        assertNotEquals(HttpStatus.FORBIDDEN, status);
    }

    // --- Raiz da API: redireciona para o Swagger UI, sem exigir token ---

    @Test
    void root_ShouldRedirectToSwaggerUi_WithoutToken() {
        // O Location vem absoluto (o RedirectView monta a URL completa) e a porta do servidor é aleatória,
        // então a asserção casa o path — mesmo idioma do Location no AuthControllerTest.
        send(HttpMethod.GET, "/", null, null)
                .expectStatus().is3xxRedirection()
                .expectHeader().valueMatches("Location", ".*/swagger-ui/index\\.html");
    }

    // --- GET de negócio: USER ou ADMIN ---

    @Test
    void businessGet_ShouldRejectAnonymous_With401() {
        send(HttpMethod.GET, "/universities", null, null).expectStatus().isUnauthorized();
    }

    @Test
    void businessGet_ShouldChallengeWithBearer_WhenAnonymous() {
        // RFC 6750 §3: o 401 de um recurso protegido por Bearer anuncia ao cliente o scheme aceito.
        send(HttpMethod.GET, "/universities", null, null)
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals("WWW-Authenticate", "Bearer");
    }

    @Test
    void businessGet_ShouldAllowUser_With200() {
        send(HttpMethod.GET, "/universities", userToken, null).expectStatus().isOk();
    }

    @Test
    void businessGet_ShouldAllowAdmin_With200() {
        send(HttpMethod.GET, "/universities", adminToken, null).expectStatus().isOk();
    }

    // --- POST/PUT/DELETE de negócio: somente ADMIN ---

    @Test
    void businessPost_ShouldRejectAnonymous_With401() {
        send(HttpMethod.POST, "/universities", null, "{}").expectStatus().isUnauthorized();
    }

    @Test
    void businessPost_ShouldRejectUser_With403() {
        send(HttpMethod.POST, "/universities", userToken, "{}").expectStatus().isForbidden();
    }

    @Test
    void businessPost_ShouldReachController_AsAdmin() {
        // ADMIN passa na autorização; corpo vazio falha no @Valid -> 400 (prova que chegou ao controller).
        send(HttpMethod.POST, "/universities", adminToken, "{}").expectStatus().isBadRequest();
    }

    @Test
    void businessDelete_ShouldRejectUser_With403() {
        String path = "/universities/" + UUID.randomUUID();
        send(HttpMethod.DELETE, path, userToken, null).expectStatus().isForbidden();
    }

    @Test
    void businessDelete_ShouldReachController_AsAdmin() {
        // ADMIN passa na autorização; id inexistente -> 404 (prova que chegou ao controller/service).
        // O If-Match é obrigatório nas escritas: sem ele a requisição pararia no 428 e não provaria nada
        // sobre autorização. O coringa "*" é o mais barato aqui, porque não exige ler o recurso antes.
        String path = "/universities/" + UUID.randomUUID();
        client.method(HttpMethod.DELETE).uri(path)
                .headers(headers -> {
                    headers.setBearerAuth(adminToken);
                    headers.setIfMatch("*");
                })
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void businessDelete_ShouldReturn428_WhenIfMatchIsMissing_EvenForAdmin() {
        // A pré-condição e cobrada depois da autorização e antes do recurso: o ADMIN passa pelo filtro de
        // segurança e ainda assim para no 428, sem que a existência do id chegue a ser consultada.
        String path = "/universities/" + UUID.randomUUID();
        send(HttpMethod.DELETE, path, adminToken, null)
                .expectStatus().isEqualTo(HttpStatus.PRECONDITION_REQUIRED);
    }

    @Test
    void businessPut_ShouldRejectUser_With403() {
        String path = "/universities/" + UUID.randomUUID();
        send(HttpMethod.PUT, path, userToken, "{}").expectStatus().isForbidden();
    }

    // --- /users/**: ADMIN-only inclusive em GET (precedência de matcher sobre GET /**) ---

    @Test
    void usersGet_ShouldRejectAnonymous_With401() {
        send(HttpMethod.GET, "/users", null, null).expectStatus().isUnauthorized();
    }

    @Test
    void usersGet_ShouldRejectUser_With403() {
        // Mesmo sendo GET, /users/** exige ADMIN — a regra vem ANTES de GET /** (USER ou ADMIN).
        send(HttpMethod.GET, "/users", userToken, null).expectStatus().isForbidden();
    }

    @Test
    void usersGet_ShouldAllowAdmin_With200() {
        send(HttpMethod.GET, "/users", adminToken, null).expectStatus().isOk();
    }

    // --- HEAD segue a mesma matriz do GET (no Spring MVC mapeia para o handler GET) ---

    @Test
    void headBusinessGet_ShouldAllowUser_With200() {
        send(HttpMethod.HEAD, "/universities", userToken, null).expectStatus().isOk();
    }

    @Test
    void headUsers_ShouldRejectUser_With403() {
        // /users/** é ADMIN-only inclusive em HEAD (matcher path-based pega qualquer verbo) — prende a
        // regressão de um futuro GET ADMIN-only declarado como matcher GET-específico antes de GET /**.
        send(HttpMethod.HEAD, "/users", userToken, null).expectStatus().isForbidden();
    }
}
