package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.University;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repositório Spring Data JPA de {@link University}.
 *
 * Além do CRUD herdado de {@link JpaRepository}, expõe os {@code existsBy...} que o service usa para
 * validar a unicidade da sigla antes de persistir; {@code existsByAcronymAndIdNot} exclui o próprio
 * registro, para o update.
 */
@Repository
public interface UniversityRepository extends JpaRepository<University, UUID> {

    boolean existsByAcronym(String acronym);

    boolean existsByAcronymAndIdNot(String acronym, UUID id);
}
