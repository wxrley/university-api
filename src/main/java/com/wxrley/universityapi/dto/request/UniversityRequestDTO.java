package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Uppercase;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.validation.ValueOfEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada para criar ou atualizar uma universidade.
 *
 * O {@code universityType} é declarado como {@code String}, e não como o enum: assim um valor desconhecido
 * vira uma violação de Bean Validation acumulada com a dos outros campos, em vez de abortar a
 * desserialização e esconder os demais erros (a conversão fica no {@code UniversityMapper}).
 * A obrigatoriedade e os limites de tamanho dos campos estão nas anotações Bean Validation; descrições e
 * exemplos da API, nas anotações {@code @Schema}. O {@code acronym} é {@code @Uppercase} — a unicidade é
 * case-sensitive no banco, sem normalização "UC" e "uc" seriam aceitos como registros distintos. É mapeado
 * para a entidade {@code University} pelo {@code UniversityMapper}.
 */
public class UniversityRequestDTO {

    @Schema(description = "Full name of the university", examples = {"University of California"})
    @NotBlank(message = "Name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    private String name;

    @Schema(description = "Acronym of the university", examples = {"UC"})
    @NotBlank(message = "Acronym is required")
    @Size(max = 10, message = "Acronym must be at most 10 characters")
    @Uppercase
    private String acronym;

    @Schema(description = "Type of the university", examples = {"PUBLIC"}, implementation = UniversityType.class)
    @NotBlank(message = "University type is required")
    @ValueOfEnum(enumClass = UniversityType.class, label = "University type")
    private String universityType;

    public UniversityRequestDTO() {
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

    public String getUniversityType() {
        return universityType;
    }

    public void setUniversityType(String universityType) {
        this.universityType = universityType;
    }
}
