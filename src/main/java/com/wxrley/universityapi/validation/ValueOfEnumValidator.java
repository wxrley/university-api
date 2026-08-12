package com.wxrley.universityapi.validation;

import com.wxrley.universityapi.util.EnumUtils;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.hibernate.validator.constraintvalidation.HibernateConstraintValidatorContext;

/**
 * Validador da constraint {@link ValueOfEnum}: aceita o texto que {@link EnumUtils#matches} reconhece como
 * uma constante do enum declarado, e recusa o resto nomeando o valor recebido e os valores aceitos.
 */
public class ValueOfEnumValidator implements ConstraintValidator<ValueOfEnum, String> {

    // Só de leitura depois do initialize: a Jakarta Validation permite chamar isValid concorrentemente e
    // atribui a implementação a garantia de thread-safety.
    private Class<? extends Enum<?>> enumClass;

    @Override
    public void initialize(ValueOfEnum constraint) {
        this.enumClass = constraint.enumClass();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // Nulo e vazio ficam a cargo de @NotBlank; aqui só a correspondência com o enum.
        if (value == null || value.isBlank()) {
            return true;
        }
        if (EnumUtils.matches(value, enumClass)) {
            return true;
        }

        // O valor recebido entra como message parameter, e não concatenado no template, porque o texto vem do
        // cliente: a referência do Hibernate Validator classifica a concatenação como "something you should
        // ABSOLUTELY NOT do" — um valor com {chave} faria o interpolador resolver um bundle, e com ${...} o
        // motor de Expression Language avaliaria a expressão. Somado a isso, disableDefaultConstraintViolation
        // torna esta uma custom violation, forma em que a EL já vem desligada por padrão. O template é o
        // message() da anotação, e o {label} dele sai da interpolação de atributos da própria constraint.
        HibernateConstraintValidatorContext hibernateContext =
                context.unwrap(HibernateConstraintValidatorContext.class);
        hibernateContext.disableDefaultConstraintViolation();
        hibernateContext
                .addMessageParameter("invalidValue", value)
                .addMessageParameter("acceptedValues", EnumUtils.getAllValuesAsString(enumClass))
                .buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addConstraintViolation();
        return false;
    }
}
