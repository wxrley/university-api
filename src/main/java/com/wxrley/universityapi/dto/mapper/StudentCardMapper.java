package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import com.wxrley.universityapi.dto.response.StudentCardResponseDTO;
import com.wxrley.universityapi.model.StudentCard;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Mapper MapStruct entre {@link StudentCard} e seus DTOs de requisição/resposta.
 *
 * Na resposta, achata o aluno — {@code student.id/name/registrationNumber} viram
 * {@code studentId}/{@code studentName}/{@code studentRegistrationNumber}. Na conversão a partir do request,
 * ignora id, auditoria, {@code version} e o {@code student} (resolvido no service).
 */
@Mapper(config = CentralMapperConfig.class)
public interface StudentCardMapper {

    @Mapping(source = "student.id", target = "studentId")
    @Mapping(source = "student.name", target = "studentName")
    @Mapping(source = "student.registrationNumber", target = "studentRegistrationNumber")
    StudentCardResponseDTO toResponseDTO(StudentCard entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "student", ignore = true)
    StudentCard toEntity(StudentCardRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "student", ignore = true)
    void updateEntityFromDTO(StudentCardRequestDTO dto, @MappingTarget StudentCard entity);
}
