package com.wxrley.universityapi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Habilita Spring Data JPA Auditing via @EnableJpaAuditing.
 * Registra AuditingEntityListener para popular @CreatedDate e @LastModifiedDate
 * em qualquer @Entity. Alimenta createdAt e updatedAt em BaseEntity.
 *
 * Isolada em @Configuration dedicada para que slices @DataJpaTest reativem o
 * auditing via @Import(JpaAuditingConfig.class) sem carregar a aplicação inteira.
 * Importada pela anotação composta @DataJpaTestWithAuditing, que os
 * *RepositoryTest usam.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
