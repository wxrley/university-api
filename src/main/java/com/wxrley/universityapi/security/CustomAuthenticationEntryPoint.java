package com.wxrley.universityapi.security;

import com.wxrley.universityapi.exception.ApiProblemDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;

/**
 * Entry point de autenticação acionado pelo Spring Security quando uma requisição sem credenciais
 * válidas (token ausente, inválido ou expirado) atinge um endpoint protegido.
 *
 * Renderiza o 401 no formato padrão {@link ApiProblemDetail} (RFC 9457) e com o desafio {@code WWW-Authenticate: Bearer},
 * em vez da resposta default do Spring; o par para o 403 é o CustomAccessDenied.
 */
@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(CustomAuthenticationEntryPoint.class);

    private final ObjectMapper objectMapper;

    public CustomAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {

        // Auditoria de segurança (OWASP A09): sem este log, tentativas sem credenciais válidas não deixam
        // rastro. Nível INFO — a maioria é só token expirado de um usuário legítimo, não um problema em
        // si; não loga o header Authorization/token, só o contexto da requisição.
        log.info("Unauthenticated access attempt at {} {}: {}", request.getMethod(), request.getRequestURI(), authException.getMessage());

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        // Desafio de autenticação que a RFC 6750 §3 exige no 401 de um recurso protegido por Bearer:
        // anuncia ao cliente o scheme aceito. Par dos headers Allow/Accept/Retry-After que o
        // GlobalExceptionHandler propaga nos 405/415/406/429.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE + ";charset=UTF-8");

        ApiProblemDetail body = new ApiProblemDetail(ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Invalid or missing token. Log in to obtain a valid token."));
        // O instance é preenchido à mão aqui, ao contrário do GlobalExceptionHandler: esta resposta é
        // escrita direto no HttpServletResponse pelo filtro de segurança, sem passar pelo message
        // converter do Spring MVC, que é quem normalmente o preenche com a URI da requisição.
        body.setInstance(URI.create(request.getRequestURI()));
        body.setTraceId(MDC.get("traceId"));

        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
