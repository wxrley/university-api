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

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cobre a constraint composta {@link ValidEmail}.
 *
 * Estratégia: unit puro com {@link Validator} criado via
 * {@link Validation#buildDefaultValidatorFactory()} — mesmo padrão de {@code StrongPasswordTest}.
 * Exercita a regexp adicional ({@code .+@.+\..+}, que o {@code @Email} aplica além do check padrão de
 * formato), a convenção de {@code null} válido e o {@code @ReportAsSingleViolation} — uma única violação,
 * com a mensagem da própria {@code @ValidEmail}, não a do {@code @Email} interno.
 *
 * O POJO interno {@link Subject} é usado apenas como veículo para anexar {@code @ValidEmail} ao campo
 * durante a validação.
 */
class ValidEmailTest {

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

    /** POJO veículo — único papel é expor um campo anotado com {@link ValidEmail}. */
    private record Subject(@ValidEmail String email) {}

    /**
     * Inputs válidos: texto antes do {@code @}, texto depois e um ponto no domínio — o mínimo que a regexp
     * adicional exige.
     */
    static Stream<String> validEmails() {
        return Stream.of(
                "john.smith@university.edu",
                "a@b.co",
                "user+tag@sub.domain.org"
        );
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("validEmails")
    void validate_ShouldReturnNoViolations_WhenEmailIsWellFormed(String email) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(email));
        assertTrue(violations.isEmpty(),
                "A well-formed email must not produce violations; obtained: " + violations);
    }

    /**
     * Inputs que devem falhar. O caso {@code "user@nodot"} é o motivo de a regexp adicional existir: o
     * check padrão do {@code @Email} aceita domínio sem ponto; a regexp {@code .+@.+\..+} barra.
     */
    static Stream<Arguments> invalidEmails() {
        return Stream.of(
                Arguments.of("plainaddress",    "no @"),
                Arguments.of("user@nodot",      "domain without a dot (rejected only by the extra regexp)"),
                Arguments.of("user@",           "no domain"),
                Arguments.of("@university.edu", "no local part")
        );
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("invalidEmails")
    void validate_ShouldReturnViolation_WhenEmailIsMalformed(String email, String description) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(email));
        assertTrue(!violations.isEmpty(),
                "Expected a violation for [" + description + "], but the validator did not report any");
        assertTrue(violations.stream().allMatch(v -> "email".equals(v.getPropertyPath().toString())),
                "All violations must point to the 'email' field");
    }

    @Test
    void validate_ShouldReportSingleViolationWithOwnMessage_WhenEmailIsInvalid() {
        // @ReportAsSingleViolation: uma única violação, com a message da própria @ValidEmail —
        // sem ela, o cliente veria a mensagem default do @Email interno.
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject("plainaddress"));

        assertEquals(1, violations.size(),
                "Expected a single violation (@ReportAsSingleViolation); obtained: " + violations);
        assertEquals("Email must be valid", violations.iterator().next().getMessage());
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenInputIsNull() {
        // Convenção Bean Validation: null é válido; obrigatoriedade fica a cargo do @NotBlank.
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(null));
        assertTrue(violations.isEmpty(),
                "Null must be valid (nullability is @NotBlank's job); obtained: " + violations);
    }
}
