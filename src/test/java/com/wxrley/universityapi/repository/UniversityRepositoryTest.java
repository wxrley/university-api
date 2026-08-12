package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.University;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Slice JPA ({@code @DataJpaTestWithAuditing}, em H2) dos derived finders do {@link UniversityRepository}
 * usados na validação de unicidade de sigla.
 *
 * Cada teste parte de uma USP já persistida no {@code setUp} e cobre os dois finders: {@code existsByAcronym}
 * (true para a sigla existente, false para uma ausente) e {@code existsByAcronymAndIdNot} — a variante usada
 * no update, que retorna false quando a sigla pertence ao próprio registro e true quando pertence a outro,
 * comprovando que o registro sob edição é excluído da checagem de duplicidade.
 */
@DataJpaTestWithAuditing
class UniversityRepositoryTest {

    @Autowired
    private UniversityRepository universityRepository;

    private University savedUniversity;

    @BeforeEach
    void setUp() {
        universityRepository.deleteAll();

        University university = new University();
        university.setName("University of Sao Paulo");
        university.setAcronym("USP");
        university.setUniversityType(UniversityType.PUBLIC);
        savedUniversity = universityRepository.save(university);
    }

    @Test
    void existsByAcronym_ShouldReturnTrue_WhenAcronymExists() {
        // Act & Assert
        assertTrue(universityRepository.existsByAcronym("USP"));
    }

    @Test
    void existsByAcronym_ShouldReturnFalse_WhenAcronymDoesNotExist() {
        // Act & Assert
        assertFalse(universityRepository.existsByAcronym("UNICAMP"));
    }

    @Test
    void existsByAcronymAndIdNot_ShouldReturnFalse_WhenAcronymBelongsToSameRecord() {
        // Act & Assert
        assertFalse(universityRepository.existsByAcronymAndIdNot("USP", savedUniversity.getId()));
    }

    @Test
    void existsByAcronymAndIdNot_ShouldReturnTrue_WhenAcronymBelongsToAnotherRecord() {
        // Arrange
        University another = new University();
        another.setName("State University of Campinas");
        another.setAcronym("UNICAMP");
        another.setUniversityType(UniversityType.PUBLIC);
        University savedAnother = universityRepository.save(another);

        // Act & Assert
        assertTrue(universityRepository.existsByAcronymAndIdNot("USP", savedAnother.getId()));
    }
}
