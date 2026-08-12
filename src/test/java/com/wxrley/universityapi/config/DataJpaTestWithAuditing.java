package com.wxrley.universityapi.config;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Slice de teste para repositories com Spring Data JPA Auditing habilitado.
 * Compõe @DataJpaTest, @ActiveProfiles("test") e @Import(JpaAuditingConfig.class)
 * para que os campos createdAt/updatedAt da BaseEntity sejam populados nos testes.
 *
 * Por que existe: o slice @DataJpaTest carrega apenas a infraestrutura JPA e ignora
 * @EnableJpaAuditing do contexto principal. Sem este import, AuditingEntityListener
 * não é registrado e os timestamps ficam null — o INSERT falha em colunas nullable=false.
 *
 * showSql = false: o próprio @DataJpaTest liga o show-sql por default e imprimiria cada
 * query crua via System.out — por fora do Logback e do canal único de SQL do projeto
 * (o logger org.hibernate.SQL, que o perfil test silencia em INFO). Desligado aqui,
 * na origem do default, o output dos slices fica limpo.
 *
 * Aplicada por todos os *RepositoryTest do projeto. Centralizar em uma anotação composta
 * evita que um RepositoryTest novo "esqueça" do @Import e quebre silenciosamente.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
public @interface DataJpaTestWithAuditing {
}
