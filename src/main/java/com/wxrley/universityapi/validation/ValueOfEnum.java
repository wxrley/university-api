package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo {@code String} que só aceita os valores de um enum, informado em {@code enumClass}.
 *
 * Existe para o valor inválido virar uma violação de Bean Validation como qualquer outra, e não uma falha
 * de desserialização: o campo chega ao DTO como texto, o Jackson monta o objeto inteiro e só então a
 * validação roda, o que permite este erro sair acumulado com os dos demais campos numa única resposta.
 * Um enum recusado durante a desserialização abortaria o payload inteiro no primeiro problema, e o
 * cliente descobriria os outros campos inválidos apenas na requisição seguinte.
 *
 * A correspondência fica com {@link com.wxrley.universityapi.util.EnumUtils#matches}, que normaliza o texto
 * do mesmo modo que o {@code parse} usado pelos mappers depois, então as variações de acento, caixa,
 * espaço e hífen continuam sendo aceitas.
 *
 * Permissiva com {@code null}: obrigatoriedade é de {@code @NotBlank}/{@code @NotNull} (mesma convenção de
 * {@link ValidCPF} e {@link ReasonableBirthDate}), evitando duas violações para a mesma causa raiz.
 *
 * O {@code label} nomeia o campo na mensagem — "University type", "Position" —, na forma que o resto da API
 * já usa em {@code <Label> is required}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Constraint(validatedBy = ValueOfEnumValidator.class)
public @interface ValueOfEnum {

    Class<? extends Enum<?>> enumClass();

    String label();

    String message() default "{label} is invalid: '{invalidValue}'. Accepted values: {acceptedValues}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
