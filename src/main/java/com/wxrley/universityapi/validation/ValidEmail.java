package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Email;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String como e-mail no formato adotado pelo projeto. Constraint composta de Bean Validation
 * que agrega {@link Email} com {@code regexp = ".+@.+\\..+"} (exige texto antes e depois do {@code @} e um
 * ponto no domínio).
 *
 * Por que existe: centraliza a regex num único nome, em vez de {@code @Email(regexp = ".+@.+\\..+")} cru
 * replicado em cada {@code RequestDTO} — replicação abre espaço para drift de mensagem ("is invalid" vs
 * "must be valid"). Cada campo informa a própria mensagem via {@code message} (ex.: "Institutional email
 * must be valid"), e {@link ReportAsSingleViolation} faz essa mensagem prevalecer sobre a do {@code @Email}
 * interno (sem ela, o cliente veria a mensagem default do {@code @Email}).
 *
 * Não cobre nullability — {@code null} é válido (Bean Validation default); combine com {@code @NotBlank}
 * quando o e-mail for obrigatório.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Constraint(validatedBy = {})
@ReportAsSingleViolation
@Email(regexp = ".+@.+\\..+")
public @interface ValidEmail {

    String message() default "Email must be valid";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
