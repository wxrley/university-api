package com.wxrley.universityapi.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Projeção de saída de um aluno nas respostas da API.
 *
 * Envelope plano com os dados do aluno e as relações achatadas: o departamento em
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym} e o orientador em
 * {@code teacherId}/{@code teacherName} (nulos quando sem orientador), preenchidos pelo
 * {@code StudentMapper}, além do id e dos timestamps de auditoria. Descrições e exemplos do OpenAPI vêm das
 * anotações {@code @Schema}.
 */
public class StudentResponseDTO {

    @Schema(description = "Unique identifier of the student", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;

    @Schema(description = "Full name of the student", examples = {"John Smith"})
    private String name;

    @Schema(description = "Date of birth of the student", examples = {"2000-05-15"})
    private LocalDate birthDate;

    @Schema(description = "Student's document number (CPF)", examples = {"12345678909"})
    private String documentNumber;

    @Schema(description = "Academic registration number of the student", examples = {"2024001234"})
    private String registrationNumber;

    @Schema(description = "Institutional email of the student", examples = {"john.smith@university.edu"})
    private String institutionalEmail;

    @Schema(description = "Contact phone number of the student", examples = {"+5511999999999"})
    private String phone;

    // Dados do departamento vinculado, mapeados pelo StudentMapper a partir de Student.department
    @Schema(description = "Unique identifier of the student's department", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID departmentId;

    @Schema(description = "Name of the student's department", examples = {"Computer Science Department"})
    private String departmentName;

    @Schema(description = "Acronym of the student's department", examples = {"CS"})
    private String departmentAcronym;

    // Dados do professor orientador, mapeados pelo StudentMapper a partir de Student.teacher
    @Schema(description = "Unique identifier of the student's advisor teacher", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID teacherId;

    @Schema(description = "Name of the student's advisor teacher", examples = {"John Smith"})
    private String teacherName;

    @Schema(description = "Timestamp when the student was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;

    @Schema(description = "Timestamp when the student was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public StudentResponseDTO() {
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

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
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

    public UUID getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(UUID teacherId) {
        this.teacherId = teacherId;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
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
