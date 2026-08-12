package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.config.PreserveWhitespace;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada do login ({@code POST /auth/login}): username e senha.
 *
 * Validação de presença e tamanho nas anotações Bean Validation; o {@code username} é {@code @Lowercase} —
 * mesma normalização usada no cadastro, para o login continuar case-insensitive. O {@code password} é
 * {@code @PreserveWhitespace} (senha é opaca, não sofre trim). Consumido pelo {@code AuthService.login}.
 */
public class AuthLoginRequestDTO {

    @Schema(description = "Login username", examples = {"john.smith"})
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    @Lowercase
    private String username;

    @Schema(description = "Account password", examples = {"Str0ng@Passw0rd"})
    @NotBlank(message = "Password is required")
    @PreserveWhitespace
    private String password;

    public AuthLoginRequestDTO() {
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
