package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String como CPF válido — confere os dois dígitos verificadores do algoritmo oficial, não só
 * o formato. Complementa {@code @Size(min = 11, max = 11)}/{@code @Pattern("\\d{11}")}, que só garantem 11
 * dígitos numéricos: sem esta constraint, "00000000000" ou qualquer sequência aleatória de 11 dígitos passa
 * como CPF válido.
 *
 * Permissiva com formato incorreto — {@link ValidCPFValidator} retorna válido para qualquer valor que não
 * seja exatamente 11 dígitos, deixando esse erro a cargo de {@code @Size}/{@code @Pattern} (mesma convenção
 * de {@link ExpiryAfterIssueDateValidator}, que delega ausência de data ao {@code @NotNull}). Não cobre
 * nullability — {@code null} é considerado válido (Bean Validation default); combine com {@code @NotBlank}
 * quando o CPF for obrigatório.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Constraint(validatedBy = ValidCPFValidator.class)
public @interface ValidCPF {

    String message() default "Document number is not a valid CPF";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
