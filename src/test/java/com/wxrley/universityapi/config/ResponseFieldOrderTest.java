package com.wxrley.universityapi.config;

import com.wxrley.universityapi.dto.response.AuthLoginResponseDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Prende a ordem dos campos que os DTOs de resposta publicam: a de declaração na classe, que é a mesma que
 * o schema do OpenAPI e os READMEs mostram.
 *
 * A ordem não é escolha do DTO, é do {@link ObjectMapper}: o default do Jackson 3 serializa em ordem
 * alfabética e ainda promove os campos vindos do construtor, e são as duas chaves
 * {@code spring.jackson.mapper.sort-*} do {@code application.properties} que o desligam. Como nenhuma
 * asserção da suíte depende da ordem das chaves de um JSON, removê-las mudaria toda resposta da API sem
 * nada ficar vermelho.
 *
 * As duas classes cobrem as duas formas em que os DTOs do projeto aparecem, e cada uma responde por uma das
 * chaves: {@link UniversityResponseDTO} é POJO com setters (ordem alfabética), e
 * {@link AuthLoginResponseDTO} tem construtor com argumentos mais um campo de valor fixo fora dele (campos
 * do construtor à frente).
 *
 * Usa {@code @JsonTest} pelo mesmo motivo do {@link StringTrimDeserializerTest}: é o slice que monta o
 * {@link ObjectMapper} real da aplicação, com as propriedades que o configuram.
 */
@JsonTest
@ActiveProfiles("test")
class ResponseFieldOrderTest {

    private static final Pattern JSON_PROPERTY = Pattern.compile("\"([^\"]+)\"\\s*:");

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void universityResponse_ShouldSerializeInDeclarationOrder() {
        UniversityResponseDTO dto = new UniversityResponseDTO();
        dto.setId(UUID.randomUUID());
        dto.setName("University of California");
        dto.setAcronym("UC");
        dto.setUniversityType(UniversityType.PUBLIC);

        assertEquals(List.of("id", "name", "acronym", "universityType", "createdAt", "updatedAt"),
                propertiesOf(dto));
    }

    @Test
    void authLoginResponse_ShouldSerializeInDeclarationOrder() {
        AuthLoginResponseDTO dto = new AuthLoginResponseDTO("token", "john.smith", UserRole.USER);

        assertEquals(List.of("token", "type", "username", "role"), propertiesOf(dto));
    }

    // Lê as chaves do JSON cru, e não de uma árvore desserializada: a ordem em questão é a dos bytes que
    // saem na resposta.
    private List<String> propertiesOf(Object dto) {
        Matcher matcher = JSON_PROPERTY.matcher(objectMapper.writeValueAsString(dto));

        List<String> properties = new ArrayList<>();
        while (matcher.find()) {
            properties.add(matcher.group(1));
        }
        return properties;
    }
}
