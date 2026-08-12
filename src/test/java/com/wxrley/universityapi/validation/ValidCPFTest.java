package com.wxrley.universityapi.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cobre a constraint {@link ValidCPF}.
 *
 * Mesma estratégia de {@link StrongPasswordTest}: unit puro com {@link Validator}, sem depender de
 * Spring/Jackson. Os CPFs válidos usados nos casos de teste foram conferidos manualmente pela fórmula do
 * módulo 11 antes de entrarem aqui — não são apenas exemplos "que a internet diz que são válidos".
 */
class ValidCPFTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    /** POJO veículo — único papel é expor um campo anotado com {@link ValidCPF}. */
    private record Subject(@ValidCPF String documentNumber) {}

    @ParameterizedTest
    @ValueSource(strings = {"11144477735", "52998224725"})
    void validate_ShouldReturnNoViolations_WhenCPFIsValid(String validCpf) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(validCpf));
        assertTrue(violations.isEmpty(),
                "A valid CPF must not produce violations; obtained: " + violations);
    }

    /**
     * Inputs que devem falhar:
     *   - {@code "11111111111"}: todos os dígitos iguais — passaria no módulo 11, mas nunca é emitido
     *       como CPF real; rejeitado à parte.
     *   - {@code "12345678900"}: dígitos verificadores errados (primeiro bate por coincidência, segundo não).
     *   - {@code "1234567890"}: 10 dígitos — formato incorreto, permissivo por design (fica a cargo de
     *       @Size), não deve violar @ValidCPF.
     */
    static Stream<Arguments> invalidCpfCases() {
        return Stream.of(
                Arguments.of("11111111111", true,  "all digits equal"),
                Arguments.of("12345678900", true,  "wrong check digits"),
                Arguments.of("1234567890",  false, "10 digits — not @ValidCPF's job")
        );
    }

    @ParameterizedTest(name = "[{index}] {2}")
    @MethodSource("invalidCpfCases")
    void validate_ShouldRejectOnlyMalformedChecksums_NotFormatIssues(
            String cpf, boolean expectViolation, String description) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(cpf));
        assertEquals(expectViolation, !violations.isEmpty(),
                "Unexpected violation state for [" + description + "]; obtained: " + violations);
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenInputIsNull() {
        // @ValidCPF não cobre nullability (Bean Validation default).
        // Quando o CPF é obrigatório, o callsite combina com @NotBlank.
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(null));
        assertEquals(0, violations.size(),
                "null must be ignored by @ValidCPF; obtained: " + violations);
    }
}
