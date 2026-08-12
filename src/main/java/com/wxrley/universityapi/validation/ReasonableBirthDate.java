package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo {@code LocalDate} de nascimento com um limite plausível de idade — por padrão entre 10 e
 * 120 anos, ajustáveis por {@code min} e {@code max} na declaração.
 * Complementa {@code @Past}, que só garante que a data não está no futuro: sozinho, {@code @Past} aceita
 * qualquer data passada, incluindo nascimentos implausíveis (ex.: 200 anos atrás).
 *
 * Os limites aparecem na mensagem pelos parâmetros {@code {min}} e {@code {max}}, e não escritos à mão: o
 * passo 3 da interpolação da Jakarta Validation troca todo parâmetro cujo nome casa com um atributo da
 * constraint pelo valor declarado. Assim a faixa vive num lugar só — alterar {@code min} altera o texto do
 * erro junto, sem um segundo ponto para manter em sincronia.
 *
 * Não existe suporte oficial do Jakarta Bean Validation para limites numéricos em {@code LocalDate} —
 * {@code @Min}/{@code @Max} cobrem só {@code BigDecimal}/{@code BigInteger}/inteiros (Javadoc da spec) e o
 * Hibernate Validator não traz nenhum validador correspondente para tipos temporais; esta é uma constraint
 * customizada, o mecanismo de extensão previsto pela própria especificação para esse caso.
 *
 * Permissiva com {@code null} e com datas no presente/futuro — ficam a cargo de {@code @NotNull}/
 * {@code @Past} respectivamente (mesma convenção de {@link ValidCPF}), evitando duas violações para a mesma
 * causa raiz.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Constraint(validatedBy = ReasonableBirthDateValidator.class)
public @interface ReasonableBirthDate {

    String message() default "Birth date must correspond to an age between {min} and {max} years";

    int min() default 10;

    int max() default 120;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
