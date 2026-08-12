package com.wxrley.universityapi.security;

import com.wxrley.universityapi.exception.ApiProblemDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;

/**
 * AccessDeniedHandler do Spring Security para requisições autenticadas mas sem autorização (ex.: o gate
 * ADMIN do SecurityConfig), respondendo 403.
 *
 * Serializa a falha no formato padrão {@link ApiProblemDetail} (RFC 9457), mantendo as respostas de erro de segurança
 * coerentes com o resto da API. Complementa o CustomAuthenticationEntryPoint, que trata o 401.
 */
@Component
public class CustomAccessDenied implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(CustomAccessDenied.class);

    private final ObjectMapper objectMapper;

    public CustomAccessDenied(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        // Auditoria de segurança (OWASP A09): sem este log, uma tentativa de acesso com papel insuficiente
        // não deixa rastro. Nível WARN: só ocorre com uma Authentication já válida tentando algo fora do
        // seu papel, evento raro e digno da atenção do operador. A Authentication no contexto é sempre a
        // do usuário autenticado — o AccessDeniedException ocorre pós-login, e o ExceptionTranslationFilter
        // a preserva antes de chamar este handler.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication != null ? authentication.getName() : "unknown";
        log.warn("Access denied for user '{}' at {} {}", username, request.getMethod(), request.getRequestURI());

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE + ";charset=UTF-8");

        ApiProblemDetail body = new ApiProblemDetail(ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "You do not have permission to access this resource"));
        // O instance é preenchido à mão aqui, ao contrário do GlobalExceptionHandler: esta resposta é
        // escrita direto no HttpServletResponse pelo filtro de segurança, sem passar pelo message
        // converter do Spring MVC, que é quem normalmente o preenche com a URI da requisição.
        body.setInstance(URI.create(request.getRequestURI()));
        body.setTraceId(MDC.get("traceId"));

        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
