package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Lowercase;
import com.wxrley.universityapi.config.Uppercase;
import com.wxrley.universityapi.validation.ValidEmail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Payload de entrada para criar ou atualizar um departamento.
 *
 * Validação (obrigatoriedade, tamanho, email) nas anotações Bean Validation; descrições e exemplos da API,
 * nas {@code @Schema}. O {@code acronym} é {@code @Uppercase} e o {@code contactEmail} é {@code @Lowercase}
 * — a unicidade dos dois é case-sensitive no banco, sem normalização "CS"/"cs" ou e-mails com caixa distinta
 * seriam aceitos como registros diferentes. O {@code universityId} (obrigatório) e o {@code headId} (chefe,
 * opcional) são ids resolvidos para entidades no service. É mapeado para {@code Department} pelo
 * {@code DepartmentMapper}.
 */
public class DepartmentRequestDTO {

    @Schema(description = "Full name of the department", examples = {"Computer Science Department"})
    @NotBlank(message = "Name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    private String name;

    @Schema(description = "Acronym of the department", examples = {"CS"})
    @NotBlank(message = "Acronym is required")
    @Size(max = 10, message = "Acronym must be at most 10 characters")
    @Uppercase
    private String acronym;

    @Schema(description = "Academic unit the department belongs to", examples = {"Exact Sciences"})
    @Size(max = 100, message = "Academic unit must be at most 100 characters")
    private String academicUnit;

    @Schema(description = "Identifier of the staff member who heads the department", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID headId;

    @Schema(description = "Contact email of the department", examples = {"john.smith@university.edu"})
    @ValidEmail(message = "Contact email must be valid")
    @Size(max = 100, message = "Contact email must be at most 100 characters")
    @Lowercase
    private String contactEmail;

    @Schema(description = "Contact phone number of the department", examples = {"+5511999999999"})
    @Size(max = 20, message = "Phone must be at most 20 characters")
    private String phone;

    @Schema(description = "Physical location of the department", examples = {"Building A, Room 101"})
    @Size(max = 150, message = "Location must be at most 150 characters")
    private String location;

    // FK validada em DepartmentService.create() e update() via universityRepository.findById()
    @Schema(description = "Identifier of the university the department belongs to", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    @NotNull(message = "University ID is required")
    private UUID universityId;

    public DepartmentRequestDTO() {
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
}
