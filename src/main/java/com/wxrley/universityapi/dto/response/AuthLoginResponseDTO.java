package com.wxrley.universityapi.dto.response;

import com.wxrley.universityapi.enums.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Resposta do login: o JWT assinado e os dados do usuário autenticado.
 *
 * Inclui o {@code token}, o {@code type} ("Bearer") a usar no header {@code Authorization}, o
 * {@code username} e o {@code role}. Descrições e exemplos do OpenAPI vêm das anotações {@code @Schema}.
 */
public class AuthLoginResponseDTO {

    @Schema(description = "Signed JWT access token used to authenticate subsequent requests", examples = {"eyJhbGciOiJIUzI1NiJ9.payload.signature"})
    private String token;
    // Scheme do token; o cliente deve enviá-lo como "Bearer <token>" no header Authorization
    @Schema(description = "Token scheme to use in the Authorization header", examples = {"Bearer"})
    private String type = "Bearer";
    @Schema(description = "Login username of the authenticated user", examples = {"john.smith"})
    private String username;
    @Schema(description = "Role assigned to the authenticated user", examples = {"USER"})
    private UserRole role;

    public AuthLoginResponseDTO(String token, String username, UserRole role) {
        this.token = token;
        this.username = username;
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }
}
