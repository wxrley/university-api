package com.wxrley.universityapi.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base dos testes de integração (*IT) que exercitam o comportamento real do PostgreSQL.
 *
 * Sobe um único container PostgreSQL 16 (postgres:16-alpine, a mesma imagem do compose e do k8s)
 * compartilhado por todas as subclasses: o container é iniciado uma vez no bloco estático e vive até
 * o fim da JVM — o Ryuk do Testcontainers o remove ao final. Esse padrão singleton evita o problema
 * de um container ser parado entre classes enquanto o contexto Spring permanece em cache.
 * {@code @ServiceConnection} liga o datasource às coordenadas do container, sobrepondo as
 * propriedades de conexão. No perfil "it" o Flyway aplica as migrations no boot e o Hibernate apenas
 * valida o schema (ddl-auto=validate), exercitando o mesmo contrato de container/produção contra o
 * banco real.
 */
@SpringBootTest
@ActiveProfiles("it")
abstract class AbstractPostgresIT {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    static {
        POSTGRES.start();
    }
}
