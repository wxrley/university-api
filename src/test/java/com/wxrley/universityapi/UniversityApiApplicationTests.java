package com.wxrley.universityapi;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Teste de fumaça de carga de contexto da aplicação.
 *
 * Sobe o contexto Spring completo com {@code @SpringBootTest} sob o perfil {@code test} (H2 em memória,
 * {@code ddl-auto=create-drop}, Flyway desativado); o único método, {@code contextLoads()}, é
 * deliberadamente vazio — a asserção é a própria inicialização bem-sucedida do contexto, que falha se
 * algum bean não puder ser criado.
 */
@SpringBootTest
@ActiveProfiles("test")
class UniversityApiApplicationTests {

    @Test
    void contextLoads() {
    }

}
