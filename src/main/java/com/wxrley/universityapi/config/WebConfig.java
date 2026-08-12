package com.wxrley.universityapi.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Ajustes pontuais de Spring MVC. Hoje contém apenas o redirect da raiz
 * {@code GET /} para o Swagger UI — a aplicação é uma API REST stateless, sem
 * páginas HTML, então a raiz não tem destino próprio.
 *
 * O destino {@code /swagger-ui/index.html} é o path final renderizado pelo
 * springdoc (single-hop). O alias {@code /swagger-ui.html}
 * (configurado em {@code application.properties} via
 * {@code springdoc.swagger-ui.path}) também resolve, mas adiciona um redirect
 * intermediário do springdoc — preferimos enviar o cliente direto ao destino.
 *
 * O endpoint {@code /} está liberado em {@code SecurityConfig} como rota
 * pública.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/swagger-ui/index.html");
    }
}
