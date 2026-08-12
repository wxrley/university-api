package com.wxrley.universityapi.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

/**
 * Validador próprio da constraint {@link StrongPassword}: confere que a senha não excede 72 bytes em UTF-8 —
 * o limite real do BCrypt, que o {@code BCryptPasswordEncoder} impõe lançando
 * {@code IllegalArgumentException} no {@code encode}. O {@code @Size} composto limita 72 caracteres, mas
 * caracteres multibyte podem ultrapassar 72 bytes dentro desse teto; sem esta checagem, a senha passaria na
 * validação e derrubaria o encode com 500.
 *
 * Roda junto com as constraints compostas ({@code @Size}/{@code @Pattern}) — a spec aplica a main annotation
 * e seu validador além das composing constraints. Permissivo com {@code null}, que fica a cargo do
 * {@code @NotBlank} (mesma convenção de {@link ValidCPF}).
 */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    // Limite do BCrypt: BCrypt.hashpw rejeita senhas acima de 72 bytes UTF-8 (mesma contagem daqui).
    private static final int MAX_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // Nulo fica a cargo do @NotBlank; aqui só o teto de bytes.
        if (value == null) {
            return true;
        }
        return value.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
