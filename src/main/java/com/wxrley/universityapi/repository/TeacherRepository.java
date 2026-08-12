package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.Teacher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositório Spring Data JPA de {@link Teacher}.
 *
 * As leituras usam {@code @EntityGraph} para trazer o {@code department} junto (evita N+1 com
 * {@code open-in-view=false}). A relação muitos-para-muitos com {@code Employee} é modelada pela link entity
 * {@code TeacherEmployee}, não por uma coleção JPA: a consulta de associação é subquery sobre ela e as
 * escritas, {@code @Query} nativo sobre a tabela {@code teacher_employee}.
 */
@Repository
public interface TeacherRepository extends JpaRepository<Teacher, UUID> {

    @Override
    @EntityGraph(attributePaths = {"department"})
    Page<Teacher> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"department"})
    Optional<Teacher> findById(UUID id);

    /**
     * Busca um professor pelo id sem carregar as relações.
     *
     * Usada na exclusão: o {@code findById} acima traz o {@code department} pelo {@code @EntityGraph}, e
     * trazê-lo o deixa gerenciado no contexto de persistência. Quando o professor chefia o próprio departamento, o
     * {@code Department.head} desse departamento aponta para a entidade em remoção e o Hibernate aborta o
     * flush antes de emitir o DELETE, sem o qual o {@code ON DELETE SET NULL} do banco não zera a chefia.
     *
     * @param id identificador do professor
     * @return o professor, com o {@code department} não inicializado
     */
    @Query("SELECT t FROM Teacher t WHERE t.id = :id")
    Optional<Teacher> findByIdWithoutRelations(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"department"})
    Page<Teacher> findByDepartmentId(UUID departmentId, Pageable pageable);

    /**
     * Lista, paginados, os professores associados a um funcionário (subquery sobre {@code TeacherEmployee}).
     *
     * @param employeeId id do funcionário
     * @param pageable página e ordenação
     * @return a página de professores ligados ao funcionário
     */
    @EntityGraph(attributePaths = {"department"})
    @Query("SELECT t FROM Teacher t WHERE t.id IN "
            + "(SELECT te.teacher.id FROM TeacherEmployee te WHERE te.employee.id = :employeeId)")
    Page<Teacher> findByEmployeesId(@Param("employeeId") UUID employeeId, Pageable pageable);

    /**
     * Retorna {@code true} se já existe a associação entre o professor e o funcionário.
     *
     * @param teacherId id do professor
     * @param employeeId id do funcionário
     * @return {@code true} se o par já está vinculado
     */
    @Query("SELECT COUNT(te) > 0 FROM TeacherEmployee te "
            + "WHERE te.teacher.id = :teacherId AND te.employee.id = :employeeId")
    boolean existsEmployeeAssociation(@Param("teacherId") UUID teacherId, @Param("employeeId") UUID employeeId);

    /**
     * Insere a associação professor–funcionário direto na tabela {@code teacher_employee} (INSERT nativo).
     *
     * A PK composta {@code (teacher_id, employee_id)} é a rede de segurança do check-then-act do service: uma
     * inserção duplicada concorrente vira {@code 23505} (→ 409), em vez de uma linha repetida.
     *
     * @param teacherId id do professor
     * @param employeeId id do funcionário
     */
    @Modifying
    @Query(value = "INSERT INTO teacher_employee (teacher_id, employee_id) VALUES (:teacherId, :employeeId)", nativeQuery = true)
    void addEmployee(@Param("teacherId") UUID teacherId, @Param("employeeId") UUID employeeId);

    /**
     * Remove a associação professor–funcionário da tabela {@code teacher_employee} (DELETE nativo).
     *
     * @param teacherId id do professor
     * @param employeeId id do funcionário
     */
    @Modifying
    @Query(value = "DELETE FROM teacher_employee WHERE teacher_id = :teacherId AND employee_id = :employeeId", nativeQuery = true)
    void removeEmployee(@Param("teacherId") UUID teacherId, @Param("employeeId") UUID employeeId);
}
