package com.wxrley.universityapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada da aplicação Spring Boot da university-api.
 *
 * O {@code @SpringBootApplication} liga a autoconfiguração e o component scan a partir deste pacote
 * ({@code com.wxrley.universityapi}); o seed do admin, a auditoria JPA, a segurança e a demais infra são
 * configurados nas classes de {@code config}/{@code security}.
 */
@SpringBootApplication
public class UniversityApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(UniversityApiApplication.class, args);
    }

}
