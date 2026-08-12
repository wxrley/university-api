package com.wxrley.universityapi.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.ObjectMapper;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Cobre o {@link StringTrimDeserializer} e a anotação de opt-out
 * {@link PreserveWhitespace}.
 *
 * Usa {@code @JsonTest} (slice oficial do Spring Boot para Jackson) em vez
 * de unit puro com {@code new ObjectMapper()}: a anotação autoconfigura o
 * {@link ObjectMapper} real da aplicação e registra todos os
 * {@code @JsonComponent}, garantindo que tanto a lógica do {@code deserialize}
 * quanto a auto-registração do {@code StringTrimDeserializer} estão cobertas
 * num único arquivo. Sem isso, alguém poderia quebrar a auto-registração
 * (renomear, remover {@code @JsonComponent}) e os testes passariam.
 *
 * Os POJOs de teste são {@code record} privados — Jackson 2.12+ suporta
 * records nativamente; evita boilerplate de getters/setters.
 */
@JsonTest
@ActiveProfiles("test")
class StringTrimDeserializerTest {

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * POJO sob trim global: campo {@code value} sem opt-out, comportamento
     * default do {@link StringTrimDeserializer} se aplica.
     */
    private record TrimmedPojo(String value) {}

    /**
     * POJO com opt-out: campo {@code value} marcado com {@link PreserveWhitespace},
     * deve cair no {@code StringDeserializer} default do Jackson (sem trim,
     * sem conversão de vazio em null).
     */
    private record OptOutPojo(@PreserveWhitespace String value) {}

    /**
     * Inputs JSON brutos e o valor esperado após desserialização. Cobrem:
     * string já limpa, whitespace ASCII nas bordas, NBSP Unicode (regression
     * de quando o deserializer usava {@code trim()} em vez de {@code strip()}),
     * só whitespace (vira null), string vazia (vira null) e whitespace
     * interno (preservado).
     */
    static Stream<Arguments> trimCases() {
        return Stream.of(
                Arguments.of("\"abc\"",                    "abc"),
                Arguments.of("\"  abc  \"",               "abc"),
                Arguments.of("\"\\u00A0abc\\u00A0\"",     "abc"),
                Arguments.of("\"   \"",                    null),
                Arguments.of("\"\"",                       null),
                Arguments.of("\"a b c\"",                  "a b c")
        );
    }

    @ParameterizedTest(name = "[{index}] {0} → {1}")
    @MethodSource("trimCases")
    void deserialize_ShouldStripAndNullifyEmpty(String jsonValue, String expected) throws Exception {
        String json = "{\"value\":" + jsonValue + "}";
        TrimmedPojo result = objectMapper.readValue(json, TrimmedPojo.class);
        assertEquals(expected, result.value());
    }

    @Test
    void deserialize_ShouldReturnNull_WhenJsonNullLiteral() throws Exception {
        TrimmedPojo result = objectMapper.readValue("{\"value\":null}", TrimmedPojo.class);
        assertNull(result.value());
    }

    @Test
    void deserialize_ShouldPreserveWhitespace_WhenFieldOptsOut() throws Exception {
        OptOutPojo result = objectMapper.readValue("{\"value\":\"  abc  \"}", OptOutPojo.class);
        assertEquals("  abc  ", result.value());
    }

    @Test
    void deserialize_ShouldPreserveWhitespaceOnly_WhenFieldOptsOut() throws Exception {
        OptOutPojo result = objectMapper.readValue("{\"value\":\"   \"}", OptOutPojo.class);
        assertEquals("   ", result.value());
    }

    @Test
    void deserialize_ShouldPreserveEmptyString_WhenFieldOptsOut() throws Exception {
        OptOutPojo result = objectMapper.readValue("{\"value\":\"\"}", OptOutPojo.class);
        assertEquals("", result.value());
    }
}
