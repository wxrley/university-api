package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.config.PreserveWhitespace;
import com.wxrley.universityapi.validation.StrongPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada do auto-cadastro ({@code POST /auth/register}): username e senha.
 *
 * Validação (username dimensionado, senha forte via {@code @StrongPassword}) nas anotações Bean Validation;
 * o {@code username} é {@code @Lowercase} — a unicidade é case-sensitive no banco. O {@code password} é
 * {@code @PreserveWhitespace}. O papel não é aceito do cliente — o {@code AuthService.register} fixa o
 * papel USER.
 */
public class AuthRegisterRequestDTO {

    @Schema(description = "Unique login username", examples = {"john.smith"})
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    @Lowercase
    private String username;

    @Schema(description = "Account password meeting strength requirements", examples = {"Str0ng@Passw0rd"})
    @NotBlank(message = "Password is required")
    @StrongPassword
    @PreserveWhitespace
    private String password;

    public AuthRegisterRequestDTO() {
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
