package com.wxrley.universityapi.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Prova que os correlation IDs chegam ao MDC: com um span ativo, o traceId e o spanId ficam
 * disponíveis para o padrão de log, que é o que permite reunir no log todas as linhas de uma
 * mesma requisição.
 *
 * Existe porque essa ligação quebra em silêncio. Ela depende de duas peças separadas — o
 * micrometer-tracing-bridge-otel, que gera os IDs, e o spring-boot-micrometer-tracing-opentelemetry,
 * que publica o {@link Tracer} e instala o wrapper de contexto que alimenta o MDC. Faltando
 * qualquer uma, o Spring cai no {@link Tracer#NOOP} sem erro nem aviso e os IDs somem dos logs —
 * foi o que aconteceu na migração para o Spring Boot 4, que moveu essa auto-configuração do
 * spring-boot-autoconfigure para um módulo à parte.
 *
 * As chaves {@code traceId} e {@code spanId} não são arbitrárias: são as que o Slf4JEventListener
 * do bridge escreve e as que o padrão de log do Spring Boot lê.
 */
@SpringBootTest
@ActiveProfiles("test")
class TracingCorrelationTest {

    @Autowired
    private Tracer tracer;

    @Test
    void tracer_ShouldBeTheRealOne_NotTheNoopFallback() {
        // O NOOP é publicado como fallback quando nenhuma auto-configuração de tracing casa; ele
        // devolve traceId vazio, então passaria despercebido em qualquer asserção sobre o log.
        assertNotSame(Tracer.NOOP, tracer);
    }

    @Test
    void mdc_ShouldCarryTheSpanIds_WhileTheSpanIsInScope() {
        Span span = tracer.nextSpan().name("correlation-probe").start();

        // Comparar com os IDs do próprio span, e não com um formato genérico, é o que prova que o
        // MDC recebeu os IDs deste span — e não sobras de outro.
        try (Tracer.SpanInScope scope = tracer.withSpan(span)) {
            assertEquals(span.context().traceId(), MDC.get("traceId"));
            assertEquals(span.context().spanId(), MDC.get("spanId"));
        } finally {
            span.end();
        }
    }

    @Test
    void mdc_ShouldBeClean_OutsideAnySpan() {
        // Fechar o escopo tem de limpar o MDC: um ID vazado carimbaria a requisição errada em todas
        // as linhas seguintes daquela thread, que é pior do que não ter correlação nenhuma.
        assertNull(MDC.get("traceId"));
        assertNull(MDC.get("spanId"));
    }
}
