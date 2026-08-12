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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Prova os dois limites de tamanho de página que a API publica: o teto de 100 e o default de 20.
 *
 * Nenhum dos dois tinha rede. O teto vem de uma única linha de configuração
 * ({@code spring.data.web.pageable.max-page-size=100}, no {@code application.properties}, valendo para
 * todos os perfis); apagá-la não removeria o limite, e sim o elevaria para **2000**, que é o default do
 * Spring — a suíte seguiria verde, os dois READMEs continuariam afirmando 100 em todas as 16 listagens, e
 * cada requisição passaria a poder montar vinte vezes mais DTOs, com o {@code @EntityGraph} carregando as
 * relações de todos eles. É regressão silenciosa: não vira erro, vira custo.
 *
 * O default de 20 não está declarado em lugar nenhum — é o valor que o Spring assume. Prendê-lo aqui é
 * melhor do que declará-lo na configuração, que só duplicaria um default do framework para poder
 * documentá-lo; o número aparece no {@code @Schema} do {@code PageResponseDTO} e nos READMEs, e é essa
 * afirmação que este teste sustenta.
 *
 * Uma rota basta: quem aplica os dois limites é o resolver de {@code Pageable} do Spring Data, o mesmo
 * para as 16 listagens — ao contrário da ordenação default, que é de cada service e por isso o
 * {@code DefaultListingOrderTest} percorre uma a uma. O banco pode estar vazio: o {@code size} do envelope
 * é o tamanho pedido (já limitado), não a quantidade de itens devolvidos.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class PageSizeLimitsTest {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;

    @Autowired
    private RestTestClient client;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String token;

    // @SpringBootTest não é transacional: cria o usuário só na primeira vez e reusa nas demais.
    @BeforeEach
    void setUp() {
        User user = userRepository.findByUsername("paging_user").orElseGet(() -> {
            User newUser = new User();
            newUser.setUsername("paging_user");
            newUser.setPassword(passwordEncoder.encode("Password@12345"));
            newUser.setRole(UserRole.USER);
            return userRepository.save(newUser);
        });
        token = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
    }

    @Test
    void requestedSize_ShouldBeCappedAtTheMaximum_WhenTheClientAsksForMore() {
        listing("?size=500").jsonPath("$.size").isEqualTo(MAX_PAGE_SIZE);
    }

    @Test
    void requestedSize_ShouldBeHonored_WhenItIsBelowTheMaximum() {
        // Sem este caso, um teto quebrado que fixasse toda página em 100 passaria pelo teste acima.
        listing("?size=50").jsonPath("$.size").isEqualTo(50);
    }

    @Test
    void size_ShouldFallBackToTheDefault_WhenTheClientOmitsIt() {
        listing("").jsonPath("$.size").isEqualTo(DEFAULT_PAGE_SIZE);
    }

    private RestTestClient.BodyContentSpec listing(String query) {
        return client.get().uri("/universities" + query)
                .headers(headers -> headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk()
                .expectBody();
    }
}
