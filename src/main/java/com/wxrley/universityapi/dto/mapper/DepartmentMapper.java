package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.enums.StaffType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Staff;
import com.wxrley.universityapi.model.Teacher;
import org.hibernate.Hibernate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

/**
 * Mapper MapStruct entre {@link Department} e seus DTOs de requisição/resposta.
 *
 * Na resposta, achata as relações para campos escalares — {@code university.id/name/acronym} e
 * {@code head.id/name} viram {@code universityId}/{@code universityName}/{@code universityAcronym} e
 * {@code headId}/{@code headName} —, e classifica o chefe em {@code headType}. Na conversão a partir do
 * request, ignora id, auditoria, {@code version} e as associações (universidade e chefe), atribuídas pelo
 * service ou pelo Hibernate, nunca pelo payload.
 */
@Mapper(config = CentralMapperConfig.class)
public interface DepartmentMapper {

    @Mapping(source = "university.id", target = "universityId")
    @Mapping(source = "university.name", target = "universityName")
    @Mapping(source = "university.acronym", target = "universityAcronym")
    @Mapping(source = "head.id", target = "headId")
    @Mapping(source = "head.name", target = "headName")
    @Mapping(source = "head", target = "headType", qualifiedByName = "headType")
    DepartmentResponseDTO toResponseDTO(Department entity);

    /**
     * Classifica o chefe do departamento no subtipo concreto a que ele pertence.
     *
     * A classe é resolvida por {@code Hibernate.getClass}, e não por {@code instanceof}: o
     * {@code Department.head} é um {@code @ManyToOne} LAZY para a classe abstrata {@code Staff}, e um proxy
     * dela não é instância de {@code Teacher} nem de {@code Employee} — um {@code instanceof} devolveria a
     * categoria errada em silêncio sempre que o departamento chegasse aqui sem o {@code @EntityGraph} que as
     * leituras do repositório aplicam.
     *
     * @param head o chefe do departamento, ou {@code null} quando o departamento não tem chefe
     * @return a categoria do chefe, ou {@code null} se não houver chefe
     * @throws IllegalStateException se o {@code Staff} for de um subtipo que este enum ainda não cobre
     */
    @Named("headType")
    default StaffType toHeadType(Staff head) {
        if (head == null) {
            return null;
        }

        Class<?> concreteClass = Hibernate.getClass(head);
        if (Teacher.class.equals(concreteClass)) {
            return StaffType.TEACHER;
        }
        if (Employee.class.equals(concreteClass)) {
            return StaffType.EMPLOYEE;
        }
        // Subtipo novo de Staff sem constante correspondente: falhar alto é melhor do que classificar o
        // chefe como algo que ele não é e mandar o cliente para o recurso errado.
        throw new IllegalStateException("Unmapped staff type: " + concreteClass.getName());
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "university", ignore = true)
    @Mapping(target = "head", ignore = true)
    Department toEntity(DepartmentRequestDTO dto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "university", ignore = true)
    @Mapping(target = "head", ignore = true)
    void updateEntityFromDTO(DepartmentRequestDTO dto, @MappingTarget Department entity);
}
