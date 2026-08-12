package com.wxrley.universityapi.dto.response;

import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Projeção de saída de um professor nas respostas da API.
 *
 * Envelope plano com os dados do professor (titulação, área, regime) e o departamento achatado em
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym} (preenchidos pelo
 * {@code TeacherMapper}), além do id e dos timestamps de auditoria. Descrições e exemplos do OpenAPI vêm das
 * anotações {@code @Schema}.
 */
public class TeacherResponseDTO {

    @Schema(description = "Unique identifier of the teacher", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;

    @Schema(description = "Full name of the teacher", examples = {"John Smith"})
    private String name;

    @Schema(description = "Teacher's document number (CPF)", examples = {"12345678909"})
    private String documentNumber;

    @Schema(description = "Institutional email of the teacher", examples = {"john.smith@university.edu"})
    private String institutionalEmail;

    @Schema(description = "Contact phone number of the teacher", examples = {"+5511999999999"})
    private String phone;

    @Schema(description = "Academic degree held by the teacher", examples = {"MASTER"})
    private TeacherAcademicDegree academicDegree;

    @Schema(description = "Work area of the teacher", examples = {"Artificial Intelligence"})
    private String workArea;

    @Schema(description = "Work schedule of the teacher", examples = {"FORTY_HOURS"})
    private TeacherWorkSchedule workSchedule;

    // Dados do departamento vinculado, mapeados pelo TeacherMapper a partir de Teacher.department
    @Schema(description = "Unique identifier of the teacher's department", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID departmentId;

    @Schema(description = "Name of the teacher's department", examples = {"Computer Science Department"})
    private String departmentName;

    @Schema(description = "Acronym of the teacher's department", examples = {"CS"})
    private String departmentAcronym;

    @Schema(description = "Timestamp when the teacher was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;

    @Schema(description = "Timestamp when the teacher was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public TeacherResponseDTO() {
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

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getInstitutionalEmail() {
        return institutionalEmail;
    }

    public void setInstitutionalEmail(String institutionalEmail) {
        this.institutionalEmail = institutionalEmail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public TeacherAcademicDegree getAcademicDegree() {
        return academicDegree;
    }

    public void setAcademicDegree(TeacherAcademicDegree academicDegree) {
        this.academicDegree = academicDegree;
    }

    public String getWorkArea() {
        return workArea;
    }

    public void setWorkArea(String workArea) {
        this.workArea = workArea;
    }

    public TeacherWorkSchedule getWorkSchedule() {
        return workSchedule;
    }

    public void setWorkSchedule(TeacherWorkSchedule workSchedule) {
        this.workSchedule = workSchedule;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(UUID departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public String getDepartmentAcronym() {
        return departmentAcronym;
    }

    public void setDepartmentAcronym(String departmentAcronym) {
        this.departmentAcronym = departmentAcronym;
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
