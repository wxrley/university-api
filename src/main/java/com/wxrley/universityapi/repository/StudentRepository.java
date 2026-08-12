package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.Student;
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
 * Repositório Spring Data JPA de {@link Student}.
 *
 * As leituras usam {@code @EntityGraph} para trazer {@code department} e {@code teacher} (orientador) junto
 * (evita N+1 com {@code open-in-view=false}). A relação muitos-para-muitos com {@code Employee} é modelada
 * pela link entity {@code StudentEmployee}, não por coleção JPA: a consulta de associação é subquery sobre
 * ela e as escritas, {@code @Query} nativo sobre {@code student_employee}. Os {@code existsBy...} alimentam
 * a validação de unicidade (documentNumber, registrationNumber, institutionalEmail) no service.
 */
@Repository
public interface StudentRepository extends JpaRepository<Student, UUID> {

    @Override
    @EntityGraph(attributePaths = {"department", "teacher"})
    Page<Student> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"department", "teacher"})
    Optional<Student> findById(UUID id);

    @EntityGraph(attributePaths = {"department", "teacher"})
    Page<Student> findByDepartmentId(UUID departmentId, Pageable pageable);

    @EntityGraph(attributePaths = {"department", "teacher"})
    Page<Student> findByTeacherId(UUID teacherId, Pageable pageable);

    /**
     * Lista, paginados, os alunos associados a um funcionário (subquery sobre {@code StudentEmployee}).
     *
     * @param employeeId id do funcionário
     * @param pageable página e ordenação
     * @return a página de alunos ligados ao funcionário
     */
    @EntityGraph(attributePaths = {"department", "teacher"})
    @Query("SELECT s FROM Student s WHERE s.id IN "
            + "(SELECT se.student.id FROM StudentEmployee se WHERE se.employee.id = :employeeId)")
    Page<Student> findByEmployeesId(@Param("employeeId") UUID employeeId, Pageable pageable);

    /**
     * Retorna {@code true} se já existe a associação entre o aluno e o funcionário.
     *
     * @param studentId id do aluno
     * @param employeeId id do funcionário
     * @return {@code true} se o par já está vinculado
     */
    @Query("SELECT COUNT(se) > 0 FROM StudentEmployee se "
            + "WHERE se.student.id = :studentId AND se.employee.id = :employeeId")
    boolean existsEmployeeAssociation(@Param("studentId") UUID studentId, @Param("employeeId") UUID employeeId);

    /**
     * Insere a associação aluno–funcionário direto na tabela {@code student_employee} (INSERT nativo).
     *
     * A PK composta {@code (student_id, employee_id)} é a rede de segurança do check-then-act do service: uma
     * inserção duplicada concorrente vira {@code 23505} (→ 409), em vez de uma linha repetida.
     *
     * @param studentId id do aluno
     * @param employeeId id do funcionário
     */
    @Modifying
    @Query(value = "INSERT INTO student_employee (student_id, employee_id) VALUES (:studentId, :employeeId)", nativeQuery = true)
    void addEmployee(@Param("studentId") UUID studentId, @Param("employeeId") UUID employeeId);

    /**
     * Remove a associação aluno–funcionário da tabela {@code student_employee} (DELETE nativo).
     *
     * @param studentId id do aluno
     * @param employeeId id do funcionário
     */
    @Modifying
    @Query(value = "DELETE FROM student_employee WHERE student_id = :studentId AND employee_id = :employeeId", nativeQuery = true)
    void removeEmployee(@Param("studentId") UUID studentId, @Param("employeeId") UUID employeeId);

    boolean existsByDocumentNumber(String documentNumber);
    boolean existsByRegistrationNumber(String registrationNumber);
    boolean existsByInstitutionalEmail(String institutionalEmail);

    boolean existsByDocumentNumberAndIdNot(String documentNumber, UUID id);
    boolean existsByRegistrationNumberAndIdNot(String registrationNumber, UUID id);
    boolean existsByInstitutionalEmailAndIdNot(String institutionalEmail, UUID id);
}
