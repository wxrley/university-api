package com.wxrley.universityapi.dto.response;

import com.wxrley.universityapi.enums.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Projeção de saída de um usuário nas respostas da API.
 *
 * Expõe id, username, papel e timestamps de auditoria — nunca a senha. Preenchido a partir da entidade pelo
 * {@code UserMapper}; descrições e exemplos do OpenAPI vêm das anotações {@code @Schema}.
 */
public class UserResponseDTO {

    @Schema(description = "Unique identifier of the user", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;
    @Schema(description = "Login username of the user", examples = {"john.smith"})
    private String username;
    @Schema(description = "Role assigned to the user", examples = {"USER"})
    private UserRole role;

    @Schema(description = "Timestamp when the user was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;
    @Schema(description = "Timestamp when the user was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public UserResponseDTO() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
