package com.wxrley.universityapi.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.ProblemDetail;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Corpo de erro da API: um {@link ProblemDetail} da RFC 9457 acrescido dos campos que este projeto publica.
 *
 * Os membros padronizados — {@code type}, {@code title}, {@code status}, {@code detail} e {@code instance} —
 * vêm do próprio ProblemDetail. Os três daqui são extension members, que a RFC autoriza
 * ("problem type definitions MAY extend the problem details object with additional members"), e a subclasse
 * é a segunda das duas formas que a referência do Spring documenta para acrescentá-los — preferida ao mapa
 * {@code properties} porque campos declarados aparecem no schema do OpenAPI, e um mapa não.
 *
 * {@code type} nunca é preenchido, então nem aparece no corpo — ausência que a RFC 9457 define como
 * equivalente a {@code about:blank}. Definir um exigiria uma URI que "SHOULD resolve to HTML documentation"
 * (RFC 9457 §4), que o projeto não tem.
 *
 * O {@code instance} carrega a rota que falhou, e não há campo próprio para ela: nas respostas que saem
 * pelo GlobalExceptionHandler quem o preenche é o próprio Spring MVC, com a URI da requisição, na hora de
 * escrever o corpo. Os três pontos que respondem fora do MVC — os dois handlers do Spring Security e o
 * fallback do {@code /error} — o preenchem por conta própria, porque ali essa etapa não acontece.
 */
@Schema(description = "Standard API error response body (RFC 9457 problem detail)")
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiProblemDetail extends ProblemDetail {

    // Fixado na construção: todo corpo de erro nasce com o instante em que foi montado, sem depender de
    // alguém lembrar de preenchê-lo — por isso não há setter, ao contrário dos outros dois campos.
    @Schema(description = "Instant the error occurred (ISO-8601, UTC)", examples = {"2026-06-24T12:00:00.482913217Z"})
    private final Instant timestamp;

    @Schema(description = "Detailed per-field errors; present only on validation failures (400)",
            examples = {"[\"name: Name is required\"]"})
    private List<String> errors;

    @Schema(description = "Correlation identifier of the request, matching the traceId in the server logs",
            examples = {"8f2b1c4d5e6a7b8c9d0e1f2a3b4c5d6e"})
    private String traceId;

    /**
     * Constrói o corpo a partir do {@link ProblemDetail} que o Spring já montou.
     *
     * Usa o construtor de cópia do ProblemDetail — o mesmo que a referência do Spring aponta como o que
     * "allows a subclass to make it easy to be created from an existing ProblemDetail" —, preservando
     * status, title e detail já resolvidos pelo framework.
     *
     * @param original o problem detail montado pelo Spring ou pelo handler
     */
    public ApiProblemDetail(ProblemDetail original) {
        super(original);
        this.timestamp = Instant.now();
    }

    /**
     * Esconde do OpenAPI o mapa de extension members herdado do {@link ProblemDetail}.
     *
     * Ele nunca aparece como campo no JSON — o {@code ProblemDetailJacksonMixin} o achata no topo do objeto
     * via {@code @JsonAnyGetter} —, mas o gerador de schema o enxerga como propriedade e documentaria um
     * objeto {@code properties} que o cliente nunca recebe. Este projeto não o usa: os campos extras são
     * declarados acima, justamente para aparecerem no contrato.
     *
     * @return o mapa da superclasse, sem alteração de comportamento
     */
    @Override
    @Schema(hidden = true)
    public Map<String, Object> getProperties() {
        return super.getProperties();
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void setErrors(List<String> errors) {
        this.errors = errors;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}
