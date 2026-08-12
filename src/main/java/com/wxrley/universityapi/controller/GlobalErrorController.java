package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.exception.ApiProblemDetail;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Fallback que substitui o {@code BasicErrorController} do Spring Boot, devolvendo o {@link ApiProblemDetail} padrão
 * da API (em vez da página/JSON Whitelabel) para erros que caem no dispatch de erro do container.
 *
 * O {@code GlobalExceptionHandler} (@RestControllerAdvice) já cobre tudo que chega ao DispatcherServlet —
 * incluindo {@code NoResourceFoundException} (rota inexistente) e o catch-all {@code Exception}. Este
 * controller fecha a lacuna restante: erros lançados antes do dispatcher (cadeia de filtros) ou um
 * {@code sendError} do container, que são encaminhados para {@code /error} sem passar pelo advice.
 *
 * Por segurança, nunca expõe a mensagem nem a stack da exceção original (mesma postura do tratamento de
 * violação de integridade no handler, que não vaza detalhes do banco): o corpo leva só status, title,
 * instance, timestamp e traceId.
 *
 * É a única resposta da API que sai SEM {@code detail}, e isso é deliberado. A RFC 9457 trata todos os
 * membros como opcionais e diz que o {@code detail}, quando presente, "ought to focus on helping the client
 * correct the problem" — aqui não há nada que ajude a corrigir, porque a causa é justamente o que este
 * controller não conta. Um texto genérico só repetiria o {@code title} com outras palavras. A RFC ainda
 * orienta que "consumers SHOULD NOT parse the 'detail' member", então a ausência não quebra cliente algum.
 */
@Hidden
@RestController
public class GlobalErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<ApiProblemDetail> handleError(HttpServletRequest request) {
        HttpStatus status = resolveStatus(request);

        ApiProblemDetail body = new ApiProblemDetail(ProblemDetail.forStatus(status));
        // O instance é preenchido aqui, e não deixado para o Spring MVC: no dispatch de erro a URI corrente
        // é /error, e o que interessa é a rota que falhou — guardada no atributo do próprio dispatch.
        Object uri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        body.setInstance(URI.create(uri != null ? uri.toString() : request.getRequestURI()));
        body.setTraceId(MDC.get("traceId"));

        return ResponseEntity.status(status).body(body);
    }

    // Lê o status do atributo padrão do dispatch de erro; cai para 500 quando ausente ou não reconhecido.
    private HttpStatus resolveStatus(HttpServletRequest request) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (statusCode instanceof Integer code) {
            HttpStatus resolved = HttpStatus.resolve(code);
            if (resolved != null) {
                return resolved;
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
