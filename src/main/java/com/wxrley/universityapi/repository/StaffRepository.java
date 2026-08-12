package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.model.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repositório Spring Data JPA do supertipo {@link Staff}.
 *
 * Expõe as checagens de unicidade GLOBAL entre todo o staff (Teacher e Employee), já que
 * {@code documentNumber} e {@code institutionalEmail} são únicos na tabela {@code staff}, não por subtipo:
 * os services de professor e funcionário validam por aqui, e o {@code DepartmentService} usa
 * {@code findById} para resolver o chefe polimórfico ({@code Department.head}). As variantes
 * {@code ...AndIdNot} excluem o próprio registro, para o update.
 */
@Repository
public interface StaffRepository extends JpaRepository<Staff, UUID> {

    boolean existsByDocumentNumber(String documentNumber);

    boolean existsByInstitutionalEmail(String institutionalEmail);

    boolean existsByDocumentNumberAndIdNot(String documentNumber, UUID id);

    boolean existsByInstitutionalEmailAndIdNot(String institutionalEmail, UUID id);
}
