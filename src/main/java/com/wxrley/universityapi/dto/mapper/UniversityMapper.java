package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.util.EnumUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Mapper MapStruct entre {@link University} e seus DTOs de requisição/resposta.
 *
 * Herda a configuração central de {@link CentralMapperConfig}. Ao converter a partir do request, ignora os
 * campos que não vêm do cliente — id, {@code createdAt}/{@code updatedAt} e {@code version} (de
 * {@code BaseEntity}) —, atribuídos pelo Hibernate ou pela auditoria, nunca pelo payload.
 */
@Mapper(config = CentralMapperConfig.class)
public interface UniversityMapper {

    UniversityResponseDTO toResponseDTO(University entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    University toEntity(UniversityRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    void updateEntityFromDTO(UniversityRequestDTO dto, @MappingTarget University entity);

    /**
     * Converte o tipo administrativo recebido como texto na constante do enum, para o MapStruct usar nos
     * dois métodos acima.
     *
     * Reusa a normalização do {@code EnumUtils} — a mesma que o {@code @ValueOfEnum} do DTO aplicou —,
     * então todo valor que passou pela validação casa aqui. Um texto desconhecido só chegaria com a
     * constraint removida do DTO, e vira {@code null}, que o {@code NOT NULL} da coluna recusa em vez de
     * gravar em silêncio.
     *
     * @param universityType o valor recebido no payload
     * @return a constante correspondente, ou {@code null} se nenhuma casar
     */
    default UniversityType toUniversityType(String universityType) {
        return EnumUtils.parse(universityType, UniversityType.class);
    }
}
