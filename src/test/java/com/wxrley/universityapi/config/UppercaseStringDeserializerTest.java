package com.wxrley.universityapi.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.ObjectMapper;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Cobre a anotação {@link Uppercase} e o {@link UppercaseStringDeserializer}.
 *
 * Mesmo padrão de {@link StringTrimDeserializerTest}: {@code @JsonTest} autoconfigura o {@code ObjectMapper}
 * real, exercitando tanto o trim/null herdado de {@link StringTrimDeserializer} quanto o uppercase, na mesma
 * passagem de desserialização.
 */
@JsonTest
@ActiveProfiles("test")
class UppercaseStringDeserializerTest {

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * POJO com campo {@code value} marcado {@link Uppercase}.
     */
    private record UppercasePojo(@Uppercase String value) {}

    /**
     * Cobre: já maiúscula, minúscula, mista, whitespace ASCII nas bordas (trim herdado antes do uppercase)
     * e só-whitespace/vazia (viram null, também herdado).
     */
    static Stream<Arguments> uppercaseCases() {
        return Stream.of(
                Arguments.of("\"UC\"",       "UC"),
                Arguments.of("\"uc\"",       "UC"),
                Arguments.of("\"Uc\"",       "UC"),
                Arguments.of("\"  uc  \"",   "UC"),
                Arguments.of("\"   \"",       null),
                Arguments.of("\"\"",          null)
        );
    }

    @ParameterizedTest(name = "[{index}] {0} → {1}")
    @MethodSource("uppercaseCases")
    void deserialize_ShouldUppercaseAfterTrim(String jsonValue, String expected) throws Exception {
        String json = "{\"value\":" + jsonValue + "}";
        UppercasePojo result = objectMapper.readValue(json, UppercasePojo.class);
        assertEquals(expected, result.value());
    }
}
