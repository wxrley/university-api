package com.wxrley.universityapi.dto.response;

import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * Projeção de saída de um funcionário nas respostas da API.
 *
 * Envelope plano com os dados do funcionário (cargo e tipo de vínculo) e o departamento achatado em
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym} (preenchidos pelo
 * {@code EmployeeMapper}), além do id e dos timestamps de auditoria. Descrições e exemplos do OpenAPI vêm das
 * anotações {@code @Schema}.
 */
public class EmployeeResponseDTO {

    @Schema(description = "Unique identifier of the employee", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;
    @Schema(description = "Full name of the employee", examples = {"John Smith"})
    private String name;
    @Schema(description = "Employee's document number (CPF)", examples = {"12345678909"})
    private String documentNumber;
    @Schema(description = "Institutional email of the employee", examples = {"john.smith@university.edu"})
    private String institutionalEmail;
    @Schema(description = "Contact phone number of the employee", examples = {"+5511999999999"})
    private String phone;
    @Schema(description = "Position held by the employee", examples = {"IT_ANALYST"})
    private EmployeePosition position;
    @Schema(description = "Employment contract type of the employee", examples = {"PERMANENT"})
    private EmployeeContractType contractType;

    // Dados do departamento vinculado, mapeados pelo EmployeeMapper a partir de Employee.department
    @Schema(description = "Unique identifier of the employee's department", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID departmentId;
    @Schema(description = "Name of the employee's department", examples = {"Computer Science Department"})
    private String departmentName;
    @Schema(description = "Acronym of the employee's department", examples = {"CS"})
    private String departmentAcronym;

    @Schema(description = "Timestamp when the employee was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;
    @Schema(description = "Timestamp when the employee was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public EmployeeResponseDTO() {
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

    public EmployeePosition getPosition() {
        return position;
    }

    public void setPosition(EmployeePosition position) {
        this.position = position;
    }

    public EmployeeContractType getContractType() {
        return contractType;
    }

    public void setContractType(EmployeeContractType contractType) {
        this.contractType = contractType;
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
