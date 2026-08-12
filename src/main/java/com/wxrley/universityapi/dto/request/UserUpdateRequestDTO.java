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
 * Payload de entrada para atualizar um usuário.
 *
 * Difere do {@code UserRequestDTO} por tornar a senha opcional: ausente, mantém a atual; presente, troca o
 * hash e revoga os tokens em aberto. Validação nas anotações Bean Validation; o {@code username} é
 * {@code @Lowercase} — a unicidade é case-sensitive no banco. O {@code password} é
 * {@code @PreserveWhitespace}. Aplicado à entidade pelo {@code UserService.update}.
 */
public class UserUpdateRequestDTO {

    @Schema(description = "Unique login username", examples = {"john.smith"})
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    @Lowercase
    private String username;

    // Opcional no update: se ausente (null), mantém a senha atual — por isso, ao contrário do
    // create (UserRequestDTO), não leva @NotBlank (resolução em UserService.update).
    @Schema(description = "New account password meeting strength requirements", examples = {"Str0ng@Passw0rd"})
    @StrongPassword
    @PreserveWhitespace
    private String password;

    @Schema(description = "Role assigned to the user", examples = {"USER"}, implementation = UserRole.class)
    @NotBlank(message = "Role is required")
    @ValueOfEnum(enumClass = UserRole.class, label = "Role")
    private String role;

    public UserUpdateRequestDTO() {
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
