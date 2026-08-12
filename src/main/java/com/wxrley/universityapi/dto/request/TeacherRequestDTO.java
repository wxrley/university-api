package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.validation.ValidCPF;
import com.wxrley.universityapi.validation.ValueOfEnum;
import com.wxrley.universityapi.validation.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.util.UUID;

/**
 * Payload de entrada para criar ou atualizar um professor.
 *
 * Validação (obrigatoriedade, tamanho, CPF de 11 dígitos com dígitos verificadores, email) nas anotações
 * Bean Validation; descrições e exemplos da API, nas {@code @Schema}. O {@code institutionalEmail} é
 * {@code @Lowercase} — a unicidade é case-sensitive no banco. O {@code departmentId} (obrigatório) é
 * resolvido para entidade no service. É mapeado para {@code Teacher} pelo {@code TeacherMapper}.
 */
public class TeacherRequestDTO {

    @Schema(description = "Full name of the teacher", examples = {"John Smith"})
    @NotBlank(message = "Name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    private String name;

    @Schema(description = "Teacher document number (CPF), 11 digits", examples = {"12345678909"})
    @NotBlank(message = "Document number is required")
    @Size(min = 11, max = 11, message = "Document number must be exactly 11 characters")
    @Pattern(regexp = "\\d{11}", message = "Document number must contain only digits")
    @ValidCPF(message = "Document number is not a valid CPF")
    private String documentNumber;

    @Schema(description = "Institutional email of the teacher", examples = {"john.smith@university.edu"})
    @NotBlank(message = "Institutional email is required")
    @ValidEmail(message = "Institutional email must be valid")
    @Size(max = 100, message = "Institutional email must be at most 100 characters")
    @Lowercase
    private String institutionalEmail;

    @Schema(description = "Contact phone number of the teacher", examples = {"+5511999999999"})
    @Size(max = 20, message = "Phone must be at most 20 characters")
    private String phone;

    @Schema(description = "Academic degree held by the teacher", examples = {"MASTER"}, implementation = TeacherAcademicDegree.class)
    @NotBlank(message = "Academic degree is required")
    @ValueOfEnum(enumClass = TeacherAcademicDegree.class, label = "Academic degree")
    private String academicDegree;

    @Schema(description = "Work area of the teacher", examples = {"Artificial Intelligence"})
    @Size(max = 100, message = "Work area must be at most 100 characters")
    private String workArea;

    @Schema(description = "Work schedule of the teacher", examples = {"FORTY_HOURS"}, implementation = TeacherWorkSchedule.class)
    @NotBlank(message = "Work schedule is required")
    @ValueOfEnum(enumClass = TeacherWorkSchedule.class, label = "Work schedule")
    private String workSchedule;

    // FK validada em TeacherService.create() e update() via departmentRepository.findById()
    @Schema(description = "Identifier of the department the teacher belongs to", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    @NotNull(message = "Department ID is required")
    private UUID departmentId;

    public TeacherRequestDTO() {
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

    public String getAcademicDegree() {
        return academicDegree;
    }

    public void setAcademicDegree(String academicDegree) {
        this.academicDegree = academicDegree;
    }

    public String getWorkArea() {
        return workArea;
    }

    public void setWorkArea(String workArea) {
        this.workArea = workArea;
    }

    public String getWorkSchedule() {
        return workSchedule;
    }

    public void setWorkSchedule(String workSchedule) {
        this.workSchedule = workSchedule;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(UUID departmentId) {
        this.departmentId = departmentId;
    }
}
