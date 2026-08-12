package com.wxrley.universityapi.dto.response;

import com.wxrley.universityapi.enums.UniversityType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Projeção de saída de uma universidade nas respostas da API.
 *
 * Envelope plano com os campos da universidade mais o id e os timestamps de auditoria
 * ({@code createdAt}/{@code updatedAt}); preenchido a partir da entidade pelo {@code UniversityMapper}.
 * Descrições e exemplos para o OpenAPI vêm das anotações {@code @Schema} dos campos.
 */
public class UniversityResponseDTO {

    @Schema(description = "Unique identifier of the university", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;
    @Schema(description = "Full name of the university", examples = {"University of California"})
    private String name;
    @Schema(description = "Acronym of the university", examples = {"UC"})
    private String acronym;
    @Schema(description = "Type of the university", examples = {"PUBLIC"})
    private UniversityType universityType;

    @Schema(description = "Timestamp when the university was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;
    @Schema(description = "Timestamp when the university was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public UniversityResponseDTO() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAcronym() {
        return acronym;
    }

    public void setAcronym(String acronym) {
        this.acronym = acronym;
    }

    public UniversityType getUniversityType() {
        return universityType;
    }

    public void setUniversityType(UniversityType universityType) {
        this.universityType = universityType;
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
