package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.config.PreserveWhitespace;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.validation.StrongPassword;
import com.wxrley.universityapi.validation.ValueOfEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada para um administrador criar um usuário com papel arbitrário.
 *
 * Validação (username obrigatório e dimensionado, senha forte via {@code @StrongPassword}, papel
 * obrigatório) nas anotações Bean Validation; descrições e exemplos da API, nas {@code @Schema}. O
 * {@code username} é {@code @Lowercase} — a unicidade é case-sensitive no banco. O {@code password} é
 * {@code @PreserveWhitespace} (não passa pelo trim global). Convertido em {@code User} pelo
 * {@code UserService} (que aplica o hash BCrypt), não por mapper.
 */
public class UserRequestDTO {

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

    @Schema(description = "Role assigned to the user", examples = {"USER"}, implementation = UserRole.class)
    @NotBlank(message = "Role is required")
    @ValueOfEnum(enumClass = UserRole.class, label = "Role")
    private String role;

    public UserRequestDTO() {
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

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
