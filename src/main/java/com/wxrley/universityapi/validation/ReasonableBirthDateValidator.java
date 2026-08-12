package com.wxrley.universityapi.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;
import java.time.Period;

/**
 * Validador da constraint {@link ReasonableBirthDate}: confere se a idade implícita na data cabe na faixa
 * declarada na anotação, lida uma vez em {@link #initialize}. Os limites não são repetidos aqui — vêm de
 * {@code min}/{@code max}, os mesmos valores que a interpolação insere na mensagem de erro.
 */
public class ReasonableBirthDateValidator implements ConstraintValidator<ReasonableBirthDate, LocalDate> {

    private int min;
    private int max;

    @Override
    public void initialize(ReasonableBirthDate constraint) {
        this.min = constraint.min();
        this.max = constraint.max();
    }

    @Override
    public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
        // Nulo e data no presente/futuro ficam a cargo de @NotNull/@Past; aqui só a idade implícita.
        if (value == null || !value.isBefore(LocalDate.now())) {
            return true;
        }
        int age = Period.between(value, LocalDate.now()).getYears();
        return age >= min && age <= max;
    }
}
