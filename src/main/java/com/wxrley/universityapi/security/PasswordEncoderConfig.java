package com.wxrley.universityapi.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuração do {@link PasswordEncoder} da aplicação: BCrypt com custo fixo (ver {@code BCRYPT_STRENGTH}).
 *
 * O bean é injetado onde se cifra ou confere senha — {@code UserService}/{@code AuthService} no cadastro e o
 * {@code AuthenticationManager} no login.
 */
@Configuration
public class PasswordEncoderConfig {

    // Custo (work factor) do BCrypt fixado em 12, acima do default 10 da biblioteca: encarece o brute-force
    // offline de hashes vazados, com latência ainda aceitável na frequência de login. Fixar explicitamente
    // também desacopla do default da versão do Spring Security.
    private static final int BCRYPT_STRENGTH = 12;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }
}
