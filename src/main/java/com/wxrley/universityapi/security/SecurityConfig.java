package com.wxrley.universityapi.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Configuração central de autorização da API: define a {@link SecurityFilterChain} stateless baseada em
 * JWT e o {@link AuthenticationManager}.
 *
 * Concentra num só lugar as regras de acesso (paths públicos, endpoints ADMIN-only e a política por verbo
 * HTTP) que o {@code OpenApiConfig} espelha no contrato OpenAPI.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomAuthenticationEntryPoint customAuthenticationEntryPoint;
    private final CustomAccessDenied customAccessDeniedHandler;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          CustomAuthenticationEntryPoint customAuthenticationEntryPoint,
                          CustomAccessDenied customAccessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.customAuthenticationEntryPoint = customAuthenticationEntryPoint;
        this.customAccessDeniedHandler = customAccessDeniedHandler;
    }

    /**
     * Monta a cadeia de filtros: API stateless com JWT, então CSRF desligado e nenhuma
     * sessão HTTP. A ordem dos matchers importa — o primeiro que casa decide; por isso os
     * paths públicos e ADMIN-only vêm antes das regras genéricas por verbo HTTP em {@code /**}
     * (GET/HEAD para USER ou ADMIN; POST/PUT/PATCH/DELETE só ADMIN). O {@link JwtAuthenticationFilter} é
     * inserido antes do {@code UsernamePasswordAuthenticationFilter}, e 401/403 são formatados
     * por {@link CustomAuthenticationEntryPoint}/{@link CustomAccessDenied}.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/", "/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        // /error é público: o GlobalErrorController renderiza o ApiProblemDetail dos erros que caem no
                        // dispatch de erro (cadeia de filtros/container) sem exigir autenticação.
                        .requestMatchers("/error").permitAll()
                        // Actuator: health (probes liveness/readiness) e info são públicos; o restante exige
                        // ADMIN — dos sensíveis só o prometheus está na allowlist exposure.include, e o gate
                        // impede que ele vaze pela borda (ingress).
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasRole("ADMIN")

                        .requestMatchers("/users/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/**").hasAnyRole("ADMIN", "USER")
                        // HEAD mapeia para o handler GET no Spring MVC: mesma autorização do GET. Sem este
                        // matcher, HEAD cairia em anyRequest().authenticated() (qualquer papel), furando a célula GET.
                        .requestMatchers(HttpMethod.HEAD, "/**").hasAnyRole("ADMIN", "USER")
                        .requestMatchers(HttpMethod.POST, "/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/**").hasRole("ADMIN")

                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(customAuthenticationEntryPoint)
                        .accessDeniedHandler(customAccessDeniedHandler)
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
