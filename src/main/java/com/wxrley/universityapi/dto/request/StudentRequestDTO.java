package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.validation.ReasonableBirthDate;
import com.wxrley.universityapi.validation.ValidCPF;
import com.wxrley.universityapi.validation.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Payload de entrada para criar ou atualizar um aluno.
 *
 * Validação (obrigatoriedade, tamanho, CPF de 11 dígitos com dígitos verificadores, data de nascimento no
 * passado e com idade plausível, email) nas anotações Bean Validation; descrições e exemplos da API, nas
 * {@code @Schema}. O {@code institutionalEmail} é {@code @Lowercase} — a unicidade é case-sensitive no
 * banco. O {@code departmentId} (obrigatório) e o {@code teacherId} (orientador, opcional) são ids
 * resolvidos para entidades no service. É mapeado para {@code Student} pelo {@code StudentMapper}.
 */
public class StudentRequestDTO {

    @Schema(description = "Full name of the student", examples = {"John Smith"})
    @NotBlank(message = "Name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    private String name;

    @Schema(description = "Date of birth of the student", examples = {"2000-05-15"})
    @NotNull(message = "Birth date is required")
    @Past(message = "Birth date must be in the past")
    @ReasonableBirthDate
    private LocalDate birthDate;

    @Schema(description = "Student document number (CPF), 11 digits", examples = {"12345678909"})
    @NotBlank(message = "Document number is required")
    @Size(min = 11, max = 11, message = "Document number must be exactly 11 characters")
    @Pattern(regexp = "\\d{11}", message = "Document number must contain only digits")
    @ValidCPF(message = "Document number is not a valid CPF")
    private String documentNumber;

    @Schema(description = "Academic registration number of the student", examples = {"2024001234"})
    @NotBlank(message = "Registration number is required")
    @Size(max = 20, message = "Registration number must be at most 20 characters")
    private String registrationNumber;

    @Schema(description = "Institutional email of the student", examples = {"john.smith@university.edu"})
    @NotBlank(message = "Institutional email is required")
    @ValidEmail(message = "Institutional email must be valid")
    @Size(max = 100, message = "Institutional email must be at most 100 characters")
    @Lowercase
    private String institutionalEmail;

    @Schema(description = "Contact phone number of the student", examples = {"+5511999999999"})
    @Size(max = 20, message = "Phone must be at most 20 characters")
    private String phone;

    // FK validada em StudentService.create() e update() via departmentRepository.findById()
    @Schema(description = "Identifier of the department the student belongs to", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    @NotNull(message = "Department ID is required")
    private UUID departmentId;

    // Orientador opcional: o aluno pode ser criado sem professor e vinculado depois; resolvido em
    // StudentService.create()/update() via teacherRepository.findById() quando informado.
    @Schema(description = "Identifier of the advisor teacher", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID teacherId;

    public StudentRequestDTO() {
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

    public UUID getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(UUID teacherId) {
        this.teacherId = teacherId;
    }
}
