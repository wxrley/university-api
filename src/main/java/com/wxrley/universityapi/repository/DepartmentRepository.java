package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.Department;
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
 * Repositório Spring Data JPA de {@link Department}.
 *
 * As leituras de listagem e busca usam {@code @EntityGraph} para carregar {@code university} e {@code head}
 * junto (evita N+1, necessário porque {@code open-in-view=false}). Os {@code existsBy...} alimentam a
 * validação de unicidade de sigla e email de contato no service; as variantes {@code ...AndIdNot} excluem o
 * próprio registro, para o update.
 */
@Repository
public interface DepartmentRepository extends JpaRepository<Department, UUID> {

    @Override
    @EntityGraph(attributePaths = {"university", "head"})
    Page<Department> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"university", "head"})
    Optional<Department> findById(UUID id);

    /**
     * Busca um departamento pelo id sem carregar as relações.
     *
     * Usada na exclusão: o {@code findById} acima traz {@code university} e {@code head} pelo
     * {@code @EntityGraph}, e trazer o chefe o deixa gerenciado no contexto de persistência. Quando o chefe
     * pertence ao próprio departamento, o {@code Staff.department} dele aponta para a entidade em remoção e
     * o Hibernate aborta o flush antes de emitir o DELETE, sem que a FK do banco chegue a ser consultada.
     *
     * @param id identificador do departamento
     * @return o departamento, com {@code university} e {@code head} não inicializados
     */
    @Query("SELECT d FROM Department d WHERE d.id = :id")
    Optional<Department> findByIdWithoutRelations(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"university", "head"})
    Page<Department> findByUniversityId(UUID universityId, Pageable pageable);

    boolean existsByAcronym(String acronym);
    boolean existsByContactEmail(String contactEmail);

    boolean existsByAcronymAndIdNot(String acronym, UUID id);
    boolean existsByContactEmailAndIdNot(String contactEmail, UUID id);
}
