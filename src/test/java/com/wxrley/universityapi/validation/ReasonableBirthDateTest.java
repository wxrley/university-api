package com.wxrley.universityapi.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cobre a constraint {@link ReasonableBirthDate}.
 *
 * Mesma estratégia de {@link ValidCPFTest}/{@link StrongPasswordTest}: unit puro com {@link Validator}. As
 * datas de teste são calculadas a partir de {@link LocalDate#now()}, não fixas — a constraint valida idade,
 * uma data absoluta hardcoded ficaria progressivamente "mais velha" a cada execução futura.
 */
class ReasonableBirthDateTest {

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

    /** POJO veículo — único papel é expor um campo anotado com {@link ReasonableBirthDate}. */
    private record Subject(@ReasonableBirthDate LocalDate birthDate) {}

    @Test
    void validate_ShouldReturnNoViolations_WhenAgeIsTypical() {
        LocalDate birthDate = LocalDate.now().minusYears(25);
        assertTrue(validator.validate(new Subject(birthDate)).isEmpty());
    }

    @ParameterizedTest(name = "idade limite: {0} anos")
    @ValueSource(ints = {10, 120})
    void validate_ShouldReturnNoViolations_AtBoundaries(int age) {
        LocalDate birthDate = LocalDate.now().minusYears(age);
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(birthDate));
        assertTrue(violations.isEmpty(), "Idade limite " + age + " deveria ser aceita; obtido: " + violations);
    }

    @ParameterizedTest(name = "idade fora do intervalo: {0} anos")
    @ValueSource(ints = {9, 121, 200})
    void validate_ShouldReturnViolation_OutsideBoundaries(int age) {
        LocalDate birthDate = LocalDate.now().minusYears(age);
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(birthDate));
        assertTrue(!violations.isEmpty(), "Idade " + age + " deveria violar a constraint");

        // A faixa aparece na mensagem por interpolação de {min}/{max}, e é o que permite os limites viverem
        // só nos atributos da anotação. Sem esta asserção, trocar um parâmetro por um nome que não casa com
        // atributo nenhum entregaria a chave crua ao cliente, e a suíte continuaria verde.
        String message = violations.iterator().next().getMessage();
        assertEquals("Birth date must correspond to an age between 10 and 120 years", message);
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenDateIsInFuture() {
        // Permissivo de propósito: data no futuro fica a cargo de @Past, não duplica a violação.
        LocalDate future = LocalDate.now().plusDays(1);
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(future));
        assertTrue(violations.isEmpty(),
                "A future date must not violate @ReasonableBirthDate (that is @Past's job); got: " + violations);
    }

    @Test
    void validate_ShouldReturnNoViolations_WhenInputIsNull() {
        // @ReasonableBirthDate não cobre nullability (Bean Validation default); fica a cargo de @NotNull.
        Set<ConstraintViolation<Subject>> violations = validator.validate(new Subject(null));
        assertEquals(0, violations.size(),
                "null must be ignored by @ReasonableBirthDate; obtained: " + violations);
    }
}
