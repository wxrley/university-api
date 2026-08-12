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
 * Cobre a anotação {@link Lowercase} e o {@link LowercaseStringDeserializer}.
 *
 * Mesmo padrão de {@link UppercaseStringDeserializerTest}: {@code @JsonTest} autoconfigura o
 * {@code ObjectMapper} real, exercitando tanto o trim/null herdado de {@link StringTrimDeserializer} quanto
 * o lowercase, na mesma passagem de desserialização.
 */
@JsonTest
@ActiveProfiles("test")
class LowercaseStringDeserializerTest {

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * POJO com campo {@code value} marcado {@link Lowercase}.
     */
    private record LowercasePojo(@Lowercase String value) {}

    /**
     * Cobre: já minúscula, maiúscula, mista (caso típico de e-mail), whitespace ASCII nas bordas (trim
     * herdado antes do lowercase) e só-whitespace/vazia (viram null, também herdado).
     */
    static Stream<Arguments> lowercaseCases() {
        return Stream.of(
                Arguments.of("\"john@x.com\"",              "john@x.com"),
                Arguments.of("\"JOHN@X.COM\"",               "john@x.com"),
                Arguments.of("\"John.Smith@University.edu\"", "john.smith@university.edu"),
                Arguments.of("\"  john@x.com  \"",           "john@x.com"),
                Arguments.of("\"   \"",                        null),
                Arguments.of("\"\"",                           null)
        );
    }

    @ParameterizedTest(name = "[{index}] {0} → {1}")
    @MethodSource("lowercaseCases")
    void deserialize_ShouldLowercaseAfterTrim(String jsonValue, String expected) throws Exception {
        String json = "{\"value\":" + jsonValue + "}";
        LowercasePojo result = objectMapper.readValue(json, LowercasePojo.class);
        assertEquals(expected, result.value());
    }
}
