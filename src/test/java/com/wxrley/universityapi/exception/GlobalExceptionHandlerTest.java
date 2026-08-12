package com.wxrley.universityapi.exception;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.controller.UniversityController;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.service.UniversityService;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/**
 * Slice MVC ({@code @WebMvcTest}) que dirige o {@code UniversityController} como veículo para exercitar os
 * mapeamentos do {@link GlobalExceptionHandler} ({@code @RestControllerAdvice}), com {@code TestSecurityConfig}
 * e os filtros desativados ({@code addFilters = false}) para mirar só a tradução de exceções em
 * {@code ApiProblemDetail}, não a autenticação; o {@code UniversityService} é um {@code @MockitoBean}
 * configurado para lançar a exceção de cada cenário.
 *
 * Cada teste fixa uma exceção (ou um request inválido) e verifica o status HTTP, a mensagem e o formato
 * padrão do corpo ({@code status}, {@code detail}, {@code instance}, {@code timestamp}) produzidos pelo advice.
 * A bateria cobre a faixa de erros do contrato: enum inválido, JSON malformado e corpo ausente, UUID
 * inválido no path, {@code ValidationException} (unicidade nos serviços) e Bean Validation,
 * {@code BadCredentials} (401), recurso e endpoint inexistentes (404), método, media type e formato de
 * resposta não suportados (405/415/406 — no 406 o corpo chega mesmo assim, pelo fallback da RFC 9457),
 * parâmetro obrigatório ausente (400, via o mini-controller de sonda), os 409 de
 * {@code SQLState} (23503 FK / 23505 unique / default para SQLState desconhecido),
 * {@code ConflictException}, lock otimista e pessimista, sort inválido ({@code PropertyReferenceException} em
 * 400), {@code TooManyRequests} (429, com o header Retry-After quando a exception conhece os segundos
 * restantes) e o catch-all 500 que não vaza a mensagem interna.
 *
 * O {@code traceId} tem três casos: presente quando há trace ativo, ausente quando não há (o
 * {@code @JsonInclude(NON_NULL)} tira o campo em vez de devolvê-lo vazio) e presente também fora do 500 —
 * explicar a causa e identificar a ocorrência são coisas distintas.
 */
@WebMvcTest(UniversityController.class)
@Import({TestSecurityConfig.class, GlobalExceptionHandlerTest.BindingProbeController.class})
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class GlobalExceptionHandlerTest {

    // Entity tag qualquer para satisfazer o If-Match que os DELETEs passaram a exigir — o service é
    // mockado, então a pré-condição não é conferida aqui; sem o header a requisição pararia no 428 e
    // nunca alcançaria a exceção que cada teste quer exercitar.
    private static final String ETAG = "\"0\"";

    // Corpo que passa pelo @Valid, para a requisição alcançar o service mockado que lança a exceção.
    private static final String VALID_UNIVERSITY_BODY = """
            {
                "name": "University of Sao Paulo",
                "acronym": "USP",
                "universityType": "PUBLIC"
            }
            """;

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private UniversityService universityService;

    @Test
    void shouldReturn400_WhenEnumValueIsInvalid() {
        // O enum inválido chega junto de dois campos em branco de propósito: os três erros têm de sair na
        // mesma resposta, que é o que o @ValueOfEnum do DTO garante. Recusar o enum na desserialização
        // abortaria o payload no primeiro problema, escondendo name e acronym até a requisição seguinte.
        String body = """
                {
                    "name": "",
                    "acronym": "",
                    "universityType": "FEDERAL"
                }
                """;

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Validation error in the submitted data")
                // Mesmo formato dos demais erros de campo: prefixados pelo campo, dentro de errors, e na
                // ordem estável que o handler impõe (por isso a asserção pode ser por índice).
                .jsonPath("$.errors[0]").isEqualTo("acronym: Acronym is required")
                .jsonPath("$.errors[1]").isEqualTo("name: Name is required")
                .jsonPath("$.errors[2]").isEqualTo(
                        "universityType: University type is invalid: 'FEDERAL'. Accepted values: PUBLIC, PRIVATE")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenJsonIsMalformed() {
        // Arrange
        String body = "{ name: }";

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Error processing the submitted data")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenBodyIsAbsent() {
        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Error processing the submitted data")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenUuidIsInvalidInPath() {
        // Act & Assert
        client.get().uri("/universities/abc")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Parameter with invalid format in the URL")
                .jsonPath("$.instance").isEqualTo("/universities/abc")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenValidationExceptionIsThrown() {
        // Arrange
        String body = """
                {
                    "name": "University of Sao Paulo",
                    "acronym": "USP",
                    "universityType": "PUBLIC"
                }
                """;

        when(universityService.create(any()))
                .thenThrow(new ValidationException(List.of("acronym: Acronym already registered in the system")));

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Validation error in the submitted data")
                .jsonPath("$.errors[0]").isEqualTo("acronym: Acronym already registered in the system")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenBeanValidationFails() {
        // Arrange
        String body = """
                {
                    "name": "",
                    "acronym": "USP",
                    "universityType": "PUBLIC"
                }
                """;

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Validation error in the submitted data")
                .jsonPath("$.errors").isArray()
                .jsonPath("$.errors[0]").value(String.class,
                        error -> assertThat(error, containsString("name")))
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn401_WhenBadCredentialsExceptionIsThrown() {
        // Arrange
        String body = """
                {
                    "name": "University of Sao Paulo",
                    "acronym": "USP",
                    "universityType": "PUBLIC"
                }
                """;

        when(universityService.create(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isUnauthorized()
                // Desafio que a RFC 9110 §15.5.2 exige de todo 401. Este é o 401 que sai pelo advice, e não
                // pelo CustomAuthenticationEntryPoint (coberto no ApiAuthorizationTest), então é o único que
                // depende do header ser montado aqui.
                .expectHeader().valueEquals("WWW-Authenticate", "Bearer")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.detail").isEqualTo("Invalid credentials. Check your username and password.")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn404_WhenResourceNotFoundExceptionIsThrown() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new ResourceNotFoundException("University with ID " + id + " not found"));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("not found")))
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn404_WhenEndpointDoesNotExist() {
        // Act & Assert
        client.get().uri("/nonexistent-endpoint")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.detail").isEqualTo("Endpoint not found")
                .jsonPath("$.instance").isEqualTo("/nonexistent-endpoint")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn405_WhenHttpMethodIsNotSupported() {
        // Act & Assert
        client.patch().uri("/universities")
                .exchange()
                .expectStatus().isEqualTo(405)
                .expectHeader().exists("Allow")
                .expectBody()
                .jsonPath("$.status").isEqualTo(405)
                .jsonPath("$.detail").isEqualTo("HTTP method not supported for this endpoint")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn415_WhenContentTypeIsNotSupported() {
        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.TEXT_PLAIN)
                .body("plain text body")
                .exchange()
                .expectStatus().isEqualTo(415)
                .expectHeader().exists("Accept")
                .expectBody()
                .jsonPath("$.status").isEqualTo(415)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("Media type")))
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn406_WhenAcceptHeaderIsNotSupported() {
        // Arrange — corpo não-nulo força a negociação de conteúdo a falhar (Accept: application/xml
        // contra um endpoint que só produz JSON) e disparar HttpMediaTypeNotAcceptableException.
        UUID id = UUID.randomUUID();

        when(universityService.findById(id)).thenReturn(new Versioned<>(new UniversityResponseDTO(), 0L));

        // Act & Assert
        // O corpo CHEGA ao cliente, mesmo ele tendo pedido um formato que a API não produz: quando nenhum
        // media type aceito serve, o Spring MVC recai no formato da RFC 9457 para um ProblemDetail
        // ("For ProblemDetail, fall back on RFC 9457 format"). Antes da migração o corpo vinha vazio aqui,
        // porque o DTO próprio não tinha esse tratamento — quem pedia XML recebia um 406 sem explicação.
        client.get().uri("/universities/{id}", id)
                .accept(MediaType.APPLICATION_XML)
                .exchange()
                .expectStatus().isEqualTo(406)
                .expectHeader().exists("Accept")
                .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(406)
                .jsonPath("$.detail").isEqualTo("Response format (Accept) not supported for this endpoint");
    }

    @Test
    void shouldReturn400_WhenRequiredParameterIsMissing() {
        // Act & Assert
        client.get().uri("/binding-probe")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").isEqualTo("Required parameter missing or invalid in the request")
                .jsonPath("$.instance").isEqualTo("/binding-probe")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WhenUniqueConstraintIsViolated() {
        // Arrange
        String body = """
            {
                "name": "University of Sao Paulo",
                "acronym": "USP",
                "universityType": "PUBLIC"
            }
            """;

        SQLException sqlException = new SQLException("unique constraint", "23505");
        DataIntegrityViolationException ex = new DataIntegrityViolationException("unique", sqlException);

        when(universityService.create(any())).thenThrow(ex);

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").isEqualTo("Unique constraint violation: concurrent registration with a duplicate value")
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WhenForeignKeyConstraintIsViolated() {
        // Arrange
        UUID id = UUID.randomUUID();

        SQLException sqlException = new SQLException("foreign key constraint", "23503");
        DataIntegrityViolationException ex = new DataIntegrityViolationException("fk", sqlException);

        doThrow(ex).when(universityService).delete(any(UUID.class), any());

        // Act & Assert
        client.delete().uri("/universities/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").isEqualTo(
                        "Referential integrity violation: the record has dependents or references a nonexistent record")
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WithGenericMessage_WhenSQLStateIsUnknown() {
        // Arrange — SQLState 23502 (NOT NULL) cai no caminho default; sem este teste,
        // a refatoração do switch poderia regredir para uma das mensagens específicas.
        UUID id = UUID.randomUUID();

        SQLException sqlException = new SQLException("not null violation", "23502");
        DataIntegrityViolationException ex = new DataIntegrityViolationException("not null", sqlException);

        doThrow(ex).when(universityService).delete(any(UUID.class), any());

        // Act & Assert
        client.delete().uri("/universities/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").isEqualTo("Integrity violation in the submitted data")
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WhenConflictExceptionIsThrown() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new ConflictException("Cannot remove the last administrator of the system"));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("last administrator")))
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WhenOptimisticLockingFails() {
        // Arrange — o @Version em BaseEntity faz o Spring lançar ObjectOptimisticLockingFailureException
        // quando dois updates concorrentes atingem a mesma linha (lost update barrado).
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new ObjectOptimisticLockingFailureException(University.class, id));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("modified by another request")))
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn409_WhenPessimisticLockingFails() {
        // Arrange — CannotAcquireLockException é subclasse de PessimisticLockingFailureException; o teste
        // prova que o handler do supertipo a captura por herança e devolve 409, não o 500 do catch-all.
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new CannotAcquireLockException("could not obtain lock on row"));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("concurrent access conflict")))
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn400_WhenSortPropertyIsInvalid() {
        // Arrange — um sort por propriedade inexistente faz o Spring Data lançar PropertyReferenceException
        // (RuntimeException não traduzida); o handler deve devolver 400, não o 500 do catch-all.
        when(universityService.findAll(any()))
                .thenThrow(new PropertyReferenceException("nonexistentField",
                        TypeInformation.of(University.class), List.of()));

        // Act & Assert
        client.get().uri("/universities?sort=nonexistentField")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("nonexistentField")))
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn429_WithRetryAfterHeader_WhenTooManyRequestsExceptionIsThrown() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new TooManyRequestsException("Too many failed login attempts. Please try again later.", 300));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("Retry-After", "300")
                .expectBody()
                .jsonPath("$.status").isEqualTo(429)
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("Too many")))
                .jsonPath("$.instance").isEqualTo("/universities/" + id)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn429_WithoutRetryAfterHeader_WhenLockRemainingIsUnknown() {
        // Arrange — construtor sem os segundos restantes (0 = desconhecido): o header não deve ser emitido.
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new TooManyRequestsException("Too many failed login attempts. Please try again later."));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().doesNotExist("Retry-After")
                .expectBody()
                .jsonPath("$.status").isEqualTo(429)
                .jsonPath("$.timestamp").exists();
    }

    @Test
    void shouldReturn500_WhenUnexpectedErrorOccurs() {
        // Arrange
        String body = """
            {
                "name": "University of Sao Paulo",
                "acronym": "USP",
                "universityType": "PUBLIC"
            }
            """;

        when(universityService.create(any())).thenThrow(new RuntimeException("database connection failed"));

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.status").isEqualTo(500)
                .jsonPath("$.detail").isEqualTo("Internal server error")
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, not(containsString("database connection failed"))))
                .jsonPath("$.instance").isEqualTo("/universities")
                .jsonPath("$.timestamp").exists()
                .jsonPath("$.errors").doesNotExist();
    }

    @Test
    void shouldReturn500_WithTheTraceId_SoTheClientHasSomethingToReport() {
        // O 500 é o único erro cuja mensagem não diz nada ao cliente — por isso é o único que devolve o
        // identificador de correlação. É o mesmo valor que a linha de log carrega: o cliente cita, quem
        // investiga faz grep, e ninguém precisa procurar no log por horário e path.
        String traceId = "8f2b1c4d5e6a7b8c9d0e1f2a3b4c5d6e";
        MDC.put("traceId", traceId);
        try {
            when(universityService.create(any())).thenThrow(new RuntimeException("boom"));

            client.post().uri("/universities")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(VALID_UNIVERSITY_BODY)
                    .exchange()
                    .expectStatus().is5xxServerError()
                    .expectBody()
                    .jsonPath("$.traceId").isEqualTo(traceId);
        } finally {
            MDC.remove("traceId");
        }
    }

    @Test
    void shouldOmitTheTraceId_WhenThereIsNoTraceContext() {
        // Sem trace ativo o MDC devolve null e o @JsonInclude(NON_NULL) do ApiProblemDetail tira o campo:
        // melhor ausente do que presente e vazio, que mandaria o suporte atrás de um ID inexistente.
        when(universityService.create(any())).thenThrow(new RuntimeException("boom"));

        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(VALID_UNIVERSITY_BODY)
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.traceId").doesNotExist();
    }

    @Test
    void validationErrors_ShouldComeInAStableOrder_AcrossIdenticalRequests() {
        // A Bean Validation devolve as violações num Set, que não tem ordem definida: antes de ordenar, seis
        // requisições idênticas produziam quatro ordens diferentes.
        //
        // A asserção é a lista EXATA, e repetida: comparar as repetições entre si passaria por sorte se o
        // validador devolvesse a mesma ordem arbitrária duas vezes. Fixando a ordem esperada, a chance de a
        // ordenação ser removida sem o teste acusar cai para a de seis sorteios seguidos acertarem — na
        // prática, zero.
        List<String> expected = List.of(
                "acronym: Acronym is required",
                "name: Name is required",
                "universityType: University type is required");

        for (int i = 0; i < 6; i++) {
            assertEquals(expected, validationErrorsOfEmptyBody(), "validation error order is not stable");
        }
    }

    private List<String> validationErrorsOfEmptyBody() {
        JsonNode body = client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(JsonNode.class)
                .returnResult()
                .getResponseBody();
        List<String> errors = new ArrayList<>();
        body.path("errors").forEach(node -> errors.add(node.asString()));
        return errors;
    }

    @Test
    void traceId_ShouldAccompanyEveryError_NotOnlyThe500() {
        // Identificar a ocorrência e explicar a causa são coisas distintas — a RFC 9457 as separa em
        // instance e detail. Um erro bem explicado continua podendo ser contestado por um cliente, e é aí
        // que quem investiga precisa achar a requisição. Este 404 explica a causa E carrega o identificador.
        String traceId = "8f2b1c4d5e6a7b8c9d0e1f2a3b4c5d6e";
        MDC.put("traceId", traceId);
        try {
            UUID id = UUID.randomUUID();
            when(universityService.findById(id))
                    .thenThrow(new ResourceNotFoundException("University with id " + id + " not found"));

            client.get().uri("/universities/{id}", id)
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectBody()
                    .jsonPath("$.detail").value(String.class,
                            message -> assertThat(message, containsString("not found")))
                    .jsonPath("$.traceId").isEqualTo(traceId);
        } finally {
            MDC.remove("traceId");
        }
    }

    /**
     * Controller de sonda registrado só neste slice: nenhum endpoint real tem {@code @RequestParam}
     * obrigatório, então este endpoint mínimo dispara a {@code ServletRequestBindingException} pela via
     * MVC real para o teste do 400 de binding.
     */
    @RestController
    static class BindingProbeController {

        @GetMapping("/binding-probe")
        public String probe(@RequestParam String required) {
            return required;
        }
    }
}
