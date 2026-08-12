package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositório Spring Data JPA de {@link Employee}.
 *
 * As leituras usam {@code @EntityGraph} para trazer o {@code department} junto (evita N+1 com
 * {@code open-in-view=false}). As consultas de funcionários por professor/aluno ({@code findByTeachersId}/
 * {@code findByStudentsId}) são subqueries sobre as link entities {@code TeacherEmployee}/{@code StudentEmployee};
 * as escritas dessas M2M ficam nos repositórios da outra ponta ({@code TeacherRepository}/
 * {@code StudentRepository}).
 */
@Repository
public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    @Override
    @EntityGraph(attributePaths = {"department"})
    Page<Employee> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"department"})
    Optional<Employee> findById(UUID id);

    /**
     * Busca um funcionário pelo id sem carregar as relações.
     *
     * Usada na exclusão: o {@code findById} acima traz o {@code department} pelo {@code @EntityGraph}, e
     * trazê-lo o deixa gerenciado no contexto de persistência. Quando o funcionário chefia o próprio departamento, o
     * {@code Department.head} desse departamento aponta para a entidade em remoção e o Hibernate aborta o
     * flush antes de emitir o DELETE, sem o qual o {@code ON DELETE SET NULL} do banco não zera a chefia.
     *
     * @param id identificador do funcionário
     * @return o funcionário, com o {@code department} não inicializado
     */
    @Query("SELECT e FROM Employee e WHERE e.id = :id")
    Optional<Employee> findByIdWithoutRelations(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"department"})
    Page<Employee> findByDepartmentId(UUID departmentId, Pageable pageable);

    @EntityGraph(attributePaths = {"department"})
    @Query("SELECT e FROM Employee e WHERE e.id IN "
            + "(SELECT te.employee.id FROM TeacherEmployee te WHERE te.teacher.id = :teacherId)")
    Page<Employee> findByTeachersId(@Param("teacherId") UUID teacherId, Pageable pageable);

    @EntityGraph(attributePaths = {"department"})
    @Query("SELECT e FROM Employee e WHERE e.id IN "
            + "(SELECT se.employee.id FROM StudentEmployee se WHERE se.student.id = :studentId)")
    Page<Employee> findByStudentsId(@Param("studentId") UUID studentId, Pageable pageable);
}
