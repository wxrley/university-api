package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.exception.ApiProblemDetail;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Testes unitários do {@link GlobalErrorController}: confirmam que os atributos do dispatch de erro do
 * container viram um {@link ApiProblemDetail} com o status correto e que a ausência do atributo de status
 * cai para 500.
 *
 * O {@code instance} é conferido aqui porque este controller o preenche por conta própria — no dispatch de
 * erro a URI corrente é {@code /error}, e o que interessa é a rota que falhou, guardada num atributo. Nos
 * handlers do advice quem preenche é o Spring MVC, na escrita da resposta.
 */
class GlobalErrorControllerTest {

    private final GlobalErrorController controller = new GlobalErrorController();

    @Test
    void handleError_ShouldMapErrorAttributesToProblemDetail() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 503);
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/employees");

        ResponseEntity<ApiProblemDetail> response = controller.handleError(request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        ApiProblemDetail body = response.getBody();
        assertNotNull(body);
        assertEquals(503, body.getStatus());
        assertEquals(URI.create("/employees"), body.getInstance());
        assertNotNull(body.getTimestamp());

        // Sem detail, de propósito: a RFC 9457 quer que ele ajude o cliente a corrigir o problema, e aqui a
        // causa é justamente o que este controller não conta. Um texto genérico repetiria o title. Fica
        // preso por asserção para não ser "uniformizado" depois — o title carrega o que há para dizer.
        assertNull(body.getDetail());
        assertEquals("Service Unavailable", body.getTitle());
    }

    @Test
    void handleError_ShouldDefaultToInternalServerError_WhenStatusAttributeAbsent() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/error");

        ResponseEntity<ApiProblemDetail> response = controller.handleError(request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiProblemDetail body = response.getBody();
        assertNotNull(body);
        assertEquals(500, body.getStatus());
        assertEquals(URI.create("/error"), body.getInstance());
    }
}
