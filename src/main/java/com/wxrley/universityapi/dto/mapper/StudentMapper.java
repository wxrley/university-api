package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.StudentRequestDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.model.Student;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Mapper MapStruct entre {@link Student} e seus DTOs de requisição/resposta.
 *
 * Na resposta, achata as relações — {@code department.id/name/acronym} e {@code teacher.id/name} viram
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym} e {@code teacherId}/{@code teacherName}
 * (estes nulos quando o aluno não tem orientador). Na conversão a partir do request, ignora id, auditoria,
 * {@code version} e as associações {@code department}/{@code teacher} (resolvidas no service).
 */
@Mapper(config = CentralMapperConfig.class)
public interface StudentMapper {

    @Mapping(source = "department.id", target = "departmentId")
    @Mapping(source = "department.name", target = "departmentName")
    @Mapping(source = "department.acronym", target = "departmentAcronym")
    @Mapping(source = "teacher.id", target = "teacherId")
    @Mapping(source = "teacher.name", target = "teacherName")
    StudentResponseDTO toResponseDTO(Student entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "teacher", ignore = true)
    Student toEntity(StudentRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "teacher", ignore = true)
    void updateEntityFromDTO(StudentRequestDTO dto, @MappingTarget Student entity);
}
