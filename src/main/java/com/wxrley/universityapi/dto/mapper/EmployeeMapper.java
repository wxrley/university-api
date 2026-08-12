package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.util.EnumUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Mapper MapStruct entre {@link Employee} e seus DTOs de requisição/resposta.
 *
 * Na resposta, achata o departamento — {@code department.id/name/acronym} viram
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym}. Na conversão a partir do request,
 * ignora id, auditoria, {@code version} e o {@code department} (resolvido no service).
 */
@Mapper(config = CentralMapperConfig.class)
public interface EmployeeMapper {

    @Mapping(source = "department.id", target = "departmentId")
    @Mapping(source = "department.name", target = "departmentName")
    @Mapping(source = "department.acronym", target = "departmentAcronym")
    EmployeeResponseDTO toResponseDTO(Employee entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    Employee toEntity(EmployeeRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    void updateEntityFromDTO(EmployeeRequestDTO dto, @MappingTarget Employee entity);

    /**
     * Converte o cargo recebido recebido como texto na constante do enum, para o MapStruct usar nos métodos acima.
     *
     * Reusa a normalização do {@code EnumUtils} — a mesma que o {@code @ValueOfEnum} do DTO aplicou —,
     * então todo valor que passou pela validação casa aqui. Um texto desconhecido só chegaria com a
     * constraint removida do DTO, e vira {@code null}, que o {@code NOT NULL} da coluna recusa em vez de
     * gravar em silêncio.
     *
     * @param position o valor recebido no payload
     * @return a constante correspondente, ou {@code null} se nenhuma casar
     */
    default EmployeePosition toEmployeePosition(String position) {
        return EnumUtils.parse(position, EmployeePosition.class);
    }

    /**
     * Converte o tipo de vínculo recebido recebido como texto na constante do enum, para o MapStruct usar nos métodos acima.
     *
     * Reusa a normalização do {@code EnumUtils} — a mesma que o {@code @ValueOfEnum} do DTO aplicou —,
     * então todo valor que passou pela validação casa aqui. Um texto desconhecido só chegaria com a
     * constraint removida do DTO, e vira {@code null}, que o {@code NOT NULL} da coluna recusa em vez de
     * gravar em silêncio.
     *
     * @param contractType o valor recebido no payload
     * @return a constante correspondente, ou {@code null} se nenhuma casar
     */
    default EmployeeContractType toEmployeeContractType(String contractType) {
        return EnumUtils.parse(contractType, EmployeeContractType.class);
    }
}
