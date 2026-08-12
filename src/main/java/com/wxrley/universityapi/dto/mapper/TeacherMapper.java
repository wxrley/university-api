package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.util.EnumUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * Mapper MapStruct entre {@link Teacher} e seus DTOs de requisição/resposta.
 *
 * Na resposta, achata o departamento — {@code department.id/name/acronym} viram
 * {@code departmentId}/{@code departmentName}/{@code departmentAcronym}. Na conversão a partir do request,
 * ignora id, auditoria, {@code version} e o {@code department} (resolvido no service).
 */
@Mapper(config = CentralMapperConfig.class)
public interface TeacherMapper {

    @Mapping(source = "department.id", target = "departmentId")
    @Mapping(source = "department.name", target = "departmentName")
    @Mapping(source = "department.acronym", target = "departmentAcronym")
    TeacherResponseDTO toResponseDTO(Teacher entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    Teacher toEntity(TeacherRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "department", ignore = true)
    void updateEntityFromDTO(TeacherRequestDTO dto, @MappingTarget Teacher entity);

    /**
     * Converte a titulação recebida recebidoa como texto na constante do enum, para o MapStruct usar nos métodos acima.
     *
     * Reusa a normalização do {@code EnumUtils} — a mesma que o {@code @ValueOfEnum} do DTO aplicou —,
     * então todo valor que passou pela validação casa aqui. Um texto desconhecido só chegaria com a
     * constraint removida do DTO, e vira {@code null}, que o {@code NOT NULL} da coluna recusa em vez de
     * gravar em silêncio.
     *
     * @param academicDegree o valor recebido no payload
     * @return a constante correspondente, ou {@code null} se nenhuma casar
     */
    default TeacherAcademicDegree toTeacherAcademicDegree(String academicDegree) {
        return EnumUtils.parse(academicDegree, TeacherAcademicDegree.class);
    }

    /**
     * Converte o regime de trabalho recebido recebido como texto na constante do enum, para o MapStruct usar nos métodos acima.
     *
     * Reusa a normalização do {@code EnumUtils} — a mesma que o {@code @ValueOfEnum} do DTO aplicou —,
     * então todo valor que passou pela validação casa aqui. Um texto desconhecido só chegaria com a
     * constraint removida do DTO, e vira {@code null}, que o {@code NOT NULL} da coluna recusa em vez de
     * gravar em silêncio.
     *
     * @param workSchedule o valor recebido no payload
     * @return a constante correspondente, ou {@code null} se nenhuma casar
     */
    default TeacherWorkSchedule toTeacherWorkSchedule(String workSchedule) {
        return EnumUtils.parse(workSchedule, TeacherWorkSchedule.class);
    }
}
