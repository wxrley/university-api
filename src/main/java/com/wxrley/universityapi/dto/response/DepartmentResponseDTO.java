package com.wxrley.universityapi.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wxrley.universityapi.enums.StaffType;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Projeção de saída de um departamento nas respostas da API.
 *
 * Envelope plano que achata as relações: o chefe vira {@code headId}/{@code headName}/{@code headType} e a
 * universidade vira {@code universityId}/{@code universityName}/{@code universityAcronym} (preenchidos pelo
 * {@code DepartmentMapper}), além do id e dos timestamps de auditoria. Descrições e exemplos do OpenAPI vêm
 * das anotações {@code @Schema}.
 */
public class DepartmentResponseDTO {

    @Schema(description = "Unique identifier of the department", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;
    @Schema(description = "Full name of the department", examples = {"Computer Science Department"})
    private String name;
    @Schema(description = "Acronym of the department", examples = {"CS"})
    private String acronym;
    @Schema(description = "Academic unit the department belongs to", examples = {"Exact Sciences"})
    private String academicUnit;
    @Schema(description = "Unique identifier of the department's head", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID headId;
    // headId e headName são mapeados pelo DepartmentMapper a partir de Department.head (head.id e head.name).
    // O chefe é um Staff (Teacher ou Employee) referenciado por FK única no supertipo.
    @Schema(description = "Name of the department's head", examples = {"John Smith"})
    private String headName;
    // headType é derivado do subtipo concreto do Staff, não de uma coluna — é o que diz ao cliente se o
    // chefe se abre em /teachers/{id} ou em /employees/{id}. Nulo junto com os dois campos acima.
    @Schema(description = "Type of the department's head", examples = {"TEACHER"})
    private StaffType headType;
    @Schema(description = "Contact email of the department", examples = {"john.smith@university.edu"})
    private String contactEmail;
    @Schema(description = "Contact phone number of the department", examples = {"+5511999999999"})
    private String phone;
    @Schema(description = "Physical location of the department", examples = {"Building A, Room 101"})
    private String location;

    // Dados da universidade vinculada, mapeados pelo DepartmentMapper a partir de Department.university
    @Schema(description = "Unique identifier of the department's university", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID universityId;
    @Schema(description = "Name of the department's university", examples = {"University of California"})
    private String universityName;
    @Schema(description = "Acronym of the department's university", examples = {"UC"})
    private String universityAcronym;

    @Schema(description = "Timestamp when the department was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;
    @Schema(description = "Timestamp when the department was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public DepartmentResponseDTO() {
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

    public String getAcademicUnit() {
        return academicUnit;
    }

    public void setAcademicUnit(String academicUnit) {
        this.academicUnit = academicUnit;
    }

    public UUID getHeadId() {
        return headId;
    }

    public void setHeadId(UUID headId) {
        this.headId = headId;
    }

    public String getHeadName() {
        return headName;
    }

    public void setHeadName(String headName) {
        this.headName = headName;
    }

    public StaffType getHeadType() {
        return headType;
    }

    public void setHeadType(StaffType headType) {
        this.headType = headType;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public UUID getUniversityId() {
        return universityId;
    }

    public void setUniversityId(UUID universityId) {
        this.universityId = universityId;
    }

    public String getUniversityName() {
        return universityName;
    }

    public void setUniversityName(String universityName) {
        this.universityName = universityName;
    }

    public String getUniversityAcronym() {
        return universityAcronym;
    }

    public void setUniversityAcronym(String universityAcronym) {
        this.universityAcronym = universityAcronym;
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
