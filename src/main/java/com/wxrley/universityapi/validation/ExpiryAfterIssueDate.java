package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exige que {@code expiryDate} seja estritamente posterior a {@code issueDate} num
 * {@code StudentCardRequestDTO}. Constraint de classe (cross-field): só ao nível do objeto há acesso aos
 * dois campos ao mesmo tempo.
 *
 * A regra roda no {@code @Valid} do controller, na camada declarativa de validação — um único ponto que
 * cobre o create e o update do {@code StudentCardController}; o {@link ExpiryAfterIssueDateValidator}
 * prende a violação no nó {@code expiryDate}, mantendo a chave de erro no campo, não no objeto.
 *
 * Datas ausentes não violam esta regra — ficam a cargo do {@code @NotNull} de cada campo.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Constraint(validatedBy = ExpiryAfterIssueDateValidator.class)
public @interface ExpiryAfterIssueDate {

    String message() default "Expiry date must be after the issue date";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
