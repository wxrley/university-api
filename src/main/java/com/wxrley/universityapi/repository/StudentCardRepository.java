package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.StudentCard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositório Spring Data JPA de {@link StudentCard}.
 *
 * As leituras usam {@code @EntityGraph} para trazer o {@code student} junto (evita N+1 com
 * {@code open-in-view=false}). {@code findByStudentId} resolve a busca da carteira de um aluno
 * (vínculo 1:1). Os {@code existsBy...} alimentam a validação de unicidade no service —
 * {@code cardNumber} único e o vínculo 1:1 ({@code existsByStudentId}: um aluno não pode ter duas
 * carteiras); as variantes {@code ...AndIdNot} excluem o próprio registro, para o update.
 */
@Repository
public interface StudentCardRepository extends JpaRepository<StudentCard, UUID> {

    @Override
    @EntityGraph(attributePaths = {"student"})
    Page<StudentCard> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"student"})
    Optional<StudentCard> findById(UUID id);

    @EntityGraph(attributePaths = {"student"})
    Optional<StudentCard> findByStudentId(UUID studentId);

    boolean existsByCardNumber(String cardNumber);
    boolean existsByStudentId(UUID studentId);

    boolean existsByCardNumberAndIdNot(String cardNumber, UUID id);
    boolean existsByStudentIdAndIdNot(UUID studentId, UUID id);
}
