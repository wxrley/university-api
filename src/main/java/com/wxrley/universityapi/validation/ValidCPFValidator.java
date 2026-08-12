package com.wxrley.universityapi.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Validador da constraint {@link ValidCPF}: confere os dois dígitos verificadores do CPF pelo algoritmo
 * oficial (módulo 11), e rejeita as sequências de dígito único (ex.: "11111111111") que passariam no
 * algoritmo mas nunca são emitidas como CPF real — toda implementação de referência trata esse caso à parte.
 */
public class ValidCPFValidator implements ConstraintValidator<ValidCPF, String> {

    private static final Pattern ELEVEN_DIGITS = Pattern.compile("\\d{11}");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // Formato (11 dígitos numéricos) fica a cargo de @Size/@Pattern no campo; aqui só o checksum.
        if (value == null || !ELEVEN_DIGITS.matcher(value).matches()) {
            return true;
        }
        return hasValidCheckDigits(value);
    }

    private boolean hasValidCheckDigits(String cpf) {
        if (isRepeatedDigit(cpf)) {
            return false;
        }
        int firstCheckDigit = calculateCheckDigit(cpf, 9, 10);
        if (firstCheckDigit != digitAt(cpf, 9)) {
            return false;
        }
        int secondCheckDigit = calculateCheckDigit(cpf, 10, 11);
        return secondCheckDigit == digitAt(cpf, 10);
    }

    /**
     * Soma os {@code baseLength} primeiros dígitos ponderados por pesos decrescentes a partir de
     * {@code startWeight}, aplica o módulo 11 e converte no dígito verificador (resto {@code < 2} vira 0;
     * senão, {@code 11 - resto}) — mesma fórmula para os dois dígitos, variando só o tamanho da base e o
     * peso inicial (9/10 para o primeiro dígito, 10/11 para o segundo, que já inclui o primeiro na base).
     */
    private int calculateCheckDigit(String cpf, int baseLength, int startWeight) {
        int sum = 0;
        for (int i = 0; i < baseLength; i++) {
            sum += digitAt(cpf, i) * (startWeight - i);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private int digitAt(String cpf, int index) {
        return cpf.charAt(index) - '0';
    }

    private boolean isRepeatedDigit(String cpf) {
        char first = cpf.charAt(0);
        for (int i = 1; i < cpf.length(); i++) {
            if (cpf.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }
}
