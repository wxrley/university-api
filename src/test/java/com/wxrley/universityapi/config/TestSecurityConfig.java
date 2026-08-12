package com.wxrley.universityapi.config;

import com.wxrley.universityapi.security.JwtAuthenticationFilter;
import com.wxrley.universityapi.security.JwtUtil;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import static org.mockito.Mockito.mock;

/**
 * Configuração de teste que substitui a segurança de produção nos slices MVC ({@code @WebMvcTest}).
 *
 * Não é um teste: é a {@code @TestConfiguration} importada pelos {@code *ControllerTest} (e por
 * {@code GlobalExceptionHandlerTest}) para que exercitem apenas a lógica do controller — mapeamento de
 * status HTTP, {@code @Valid}, header {@code Location}, formato do JSON —, sem passar pela
 * autenticação/autorização reais.
 *
 * Os mocks de {@code JwtUtil}, {@code JwtAuthenticationFilter} e {@code UserDetailsService} são o que
 * mantém o slice de pé: o {@code JwtAuthenticationFilter} é um {@code @Component} que o
 * {@code @WebMvcTest} inclui no contexto e cujo construtor exige o {@code JwtUtil}, que o slice não
 * carrega — sem eles o contexto sequer sobe.
 *
 * Já a {@code SecurityFilterChain} com CSRF desligado e {@code anyRequest().permitAll()} não chega a
 * filtrar requisição alguma, porque os slices usam {@code @AutoConfigureMockMvc(addFilters = false)}.
 * Ela fica como rede de segurança: se os filtros forem religados, é esta cadeia que passa a valer — sem
 * ela entraria a cadeia padrão do Boot, que exige autenticação e derrubaria os nove slices de uma vez.
 */
@TestConfiguration
public class TestSecurityConfig {

    @Bean
    public JwtUtil jwtUtil() {
        return mock(JwtUtil.class);
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter() {
        return mock(JwtAuthenticationFilter.class);
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return mock(UserDetailsService.class);
    }

    @Bean
    public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
