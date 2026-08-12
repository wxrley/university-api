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
 * Cobre a constraint composta {@link StrongPassword}.
 *
 * Estratégia: unit puro com {@link Validator} criado via
 * {@link Validation#buildDefaultValidatorFactory()} — coerente com
 * {@code EnumUtilsTest}. {@code @StrongPassword} é Bean Validation puro, não
 * depende de Spring/Jackson, então não há ganho em usar slices como
 * {@code @JsonTest}.
 *
 * O POJO interno {@link Subject} é usado apenas como veículo para anexar
 * {@code @StrongPassword} ao campo durante a validação.
 */
class StrongPasswordTest {

    /** 8 caracteres NBSP (U+00A0) — Unicode whitespace que escapa ao @NotBlank ASCII. */
    private static final String EIGHT_NBSP = String.valueOf((char) 0x00A0).repeat(8);

    /** 8 caracteres ASCII space (U+0020) — barrados pelo @Pattern (não casam letra/dígito). */
    private static final String EIGHT_SPACES = " ".repeat(8);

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

    /** POJO veículo — único papel é expor um campo anotado com {@link StrongPassword}. */
    private record Subject(@StrongPassword String password) {}

    @Test
    void validate_ShouldReturnNoViolations_WhenPasswordIsStrong() {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject("Abc12345"));
        assertTrue(violations.isEmpty(),
                "A strong password must not produce violations; obtained: " + violations);
    }

    /**
     * Inputs que devem falhar na validação. Cada caso cobre uma faceta da regra de força:
     *   - {@code "Abc12"}: 5 chars → viola {@code @Size}.
     *   - {@code "abcdefgh"}: 8 chars sem maiúscula nem dígito → viola {@code @Pattern}.
     *   - {@code "ABCDEFGH"}: sem minúscula nem dígito → viola {@code @Pattern}.
     *   - {@code "abcABCDE"}: sem dígito → viola {@code @Pattern}.
     *   - {@code "12345678"}: sem letras → viola {@code @Pattern}.
     *   - {@link #EIGHT_NBSP}: regression do bug que motivou {@code @StrongPassword} —
     *       NBSP escapa ao {@code @NotBlank} ASCII; aqui é barrado pelo {@code @Pattern}.
     *   - {@link #EIGHT_SPACES}: ASCII space, mesma razão de barragem.
     *   - {@code "Aa1".repeat(25)}: 75 chars → viola o {@code @Size} máximo (teto de
     *       72 que casa o limite de 72 bytes do BCrypt, evitando truncamento silencioso).
     *   - {@code "Aa1" + "é".repeat(40)}: 43 chars (dentro do {@code @Size}), mas 83 bytes
     *       UTF-8 → viola o validador próprio de bytes ({@code StrongPasswordValidator}).
     */
    static Stream<Arguments> weakPasswordCases() {
        return Stream.of(
                Arguments.of("Abc12",     "less than 8 characters"),
                Arguments.of("abcdefgh",  "no uppercase nor digit"),
                Arguments.of("ABCDEFGH",  "no lowercase nor digit"),
                Arguments.of("abcABCDE",  "no digit"),
                Arguments.of("12345678",  "no letters"),
                Arguments.of(EIGHT_NBSP,  "8 NBSPs (regression)"),
                Arguments.of(EIGHT_SPACES, "8 ASCII spaces"),
                Arguments.of("Aa1".repeat(25), "75 characters (above the BCrypt cap of 72)"),
                Arguments.of("Aa1" + "é".repeat(40), "43 chars but 83 UTF-8 bytes (above the BCrypt cap of 72 bytes)")
        );
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("weakPasswordCases")
    void validate_ShouldReturnViolation_WhenPasswordIsWeak(String weakPassword, String description) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(weakPassword));
        assertTrue(!violations.isEmpty(),
                "Expected a violation for [" + description + "], but the validator did not report any");
        assertTrue(violations.stream().allMatch(v -> "password".equals(v.getPropertyPath().toString())),
                "All violations must point to the 'password' field");
    }

    /**
     * Senhas fortes que carregam terminador de linha — o caso real é colagem de um arquivo ou de um
     * gerenciador de senhas, que o {@code @PreserveWhitespace} do callsite preserva de propósito. As três
     * cumprem as classes de caractere exigidas; sem o {@code DOTALL} do {@code @Pattern} elas reprovariam
     * com a mensagem dessas classes, que não é a causa.
     */
    static Stream<Arguments> lineTerminatorPasswordCases() {
        return Stream.of(
                Arguments.of("MyPassw0rd\n", "trailing LF"),
                Arguments.of("MyPassw0rd\r\n", "trailing CRLF"),
                Arguments.of("MyPass\nw0rd", "LF in the middle")
        );
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("lineTerminatorPasswordCases")
    void validate_ShouldReturnNoViolations_WhenStrongPasswordContainsLineTerminator(
            String password, String description) {
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(password));
        assertTrue(violations.isEmpty(),
                "A strong password with [" + description + "] must not produce violations; obtained: " + violations);
    }

    @Test
    void validate_ShouldReportByteLimitMessage_WhenMultibytePasswordExceeds72Bytes() {
        // 43 caracteres (passa no @Size e no @Pattern), mas 83 bytes UTF-8: só o validador próprio
        // barra, com a message da anotação — prova empírica de que a main annotation e seu validador
        // rodam junto com as composing constraints (spec Bean Validation, seção 3.3).
        String multibyte = "Aa1" + "é".repeat(40);

        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(multibyte));

        assertEquals(1, violations.size(),
                "Only the byte-limit validator must fail; obtained: " + violations);
        assertEquals("Password must be at most 72 bytes", violations.iterator().next().getMessage());
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenMultibytePasswordIsExactly72Bytes() {
        // 38 caracteres, exatamente 72 bytes UTF-8 (3 + 34*2 + 1): o limite de bytes é inclusivo.
        String boundary = "Aa1" + "é".repeat(34) + "x";

        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(boundary));

        assertTrue(violations.isEmpty(),
                "A 72-byte password must not produce violations; obtained: " + violations);
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenInputIsNull() {
        // @StrongPassword não cobre nullability (Bean Validation default).
        // Quando senha é obrigatória, o callsite combina com @NotBlank.
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(null));
        assertEquals(0, violations.size(),
                "null must be ignored by @StrongPassword; obtained: " + violations);
    }
}
