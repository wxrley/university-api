package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Teste de slice JPA ({@code @DataJpaTestWithAuditing}, em H2) do {@link DepartmentRepository}.
 *
 * Exercita os derived finders de unicidade — {@code existsByAcronym}/{@code existsByContactEmail} e suas
 * variantes {@code ...AndIdNot}, que excluem o próprio registro no caminho de atualização — e o finder
 * paginado {@code findByUniversityId} (com e sem departamentos para a universidade dada).
 *
 * Cobre ainda o {@code ON DELETE SET NULL} da FK {@code head_id}: ao deletar um {@code Teacher} que é chefe
 * (head polimórfico via {@code Staff}), o banco zera {@code Department.head} sem violar a FK nem deixar
 * referência pendurada — comportamento de banco que justifica usar o JPA/H2 real em vez de mock.
 */
@DataJpaTestWithAuditing
class DepartmentRepositoryTest {

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private TestEntityManager entityManager;

    private University savedUniversity;
    private Department savedDepartment;

    @BeforeEach
    void setUp() {
        departmentRepository.deleteAll();
        universityRepository.deleteAll();

        University university = new University();
        university.setName("University of Sao Paulo");
        university.setAcronym("USP");
        university.setUniversityType(UniversityType.PUBLIC);
        savedUniversity = universityRepository.save(university);

        Department department = new Department();
        department.setName("Department of Computer Science");
        department.setAcronym("DCS");
        department.setContactEmail("dcs@usp.br");
        department.setUniversity(savedUniversity);
        savedDepartment = departmentRepository.save(department);
    }

    @Test
    void existsByAcronym_ShouldReturnTrue_WhenAcronymExists() {
        // Act & Assert
        assertTrue(departmentRepository.existsByAcronym("DCS"));
    }

    @Test
    void existsByAcronym_ShouldReturnFalse_WhenAcronymDoesNotExist() {
        // Act & Assert
        assertFalse(departmentRepository.existsByAcronym("DM"));
    }

    @Test
    void existsByContactEmail_ShouldReturnTrue_WhenEmailExists() {
        // Act & Assert
        assertTrue(departmentRepository.existsByContactEmail("dcs@usp.br"));
    }

    @Test
    void existsByContactEmail_ShouldReturnFalse_WhenEmailDoesNotExist() {
        // Act & Assert
        assertFalse(departmentRepository.existsByContactEmail("dm@usp.br"));
    }

    @Test
    void existsByAcronymAndIdNot_ShouldReturnFalse_WhenAcronymBelongsToSameRecord() {
        // Act & Assert
        assertFalse(departmentRepository.existsByAcronymAndIdNot("DCS", savedDepartment.getId()));
    }

    @Test
    void existsByAcronymAndIdNot_ShouldReturnTrue_WhenAcronymBelongsToAnotherRecord() {
        // Arrange
        Department another = new Department();
        another.setName("Department of Mathematics");
        another.setAcronym("DM");
        another.setUniversity(savedUniversity);
        Department savedAnother = departmentRepository.save(another);

        // Act & Assert
        assertTrue(departmentRepository.existsByAcronymAndIdNot("DCS", savedAnother.getId()));
    }

    @Test
    void existsByContactEmailAndIdNot_ShouldReturnFalse_WhenEmailBelongsToSameRecord() {
        // Act & Assert
        assertFalse(departmentRepository.existsByContactEmailAndIdNot("dcs@usp.br", savedDepartment.getId()));
    }

    @Test
    void existsByContactEmailAndIdNot_ShouldReturnTrue_WhenEmailBelongsToAnotherRecord() {
        // Arrange
        Department another = new Department();
        another.setName("Department of Mathematics");
        another.setAcronym("DM");
        another.setContactEmail("dm@usp.br");
        another.setUniversity(savedUniversity);
        Department savedAnother = departmentRepository.save(another);

        // Act & Assert
        assertTrue(departmentRepository.existsByContactEmailAndIdNot("dcs@usp.br", savedAnother.getId()));
    }

    @Test
    void findByUniversityId_ShouldReturnDepartments_WhenUniversityIdExists() {
        // Act
        Page<Department> page = departmentRepository.findByUniversityId(
                savedUniversity.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("DCS", page.getContent().get(0).getAcronym());
    }

    @Test
    void findByUniversityId_ShouldReturnEmpty_WhenUniversityIdDoesNotExist() {
        // Act
        Page<Department> page = departmentRepository.findByUniversityId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void deletingHead_ShouldNullDepartmentHead_ViaOnDeleteSetNull() {
        // Arrange — um professor vira chefe do departamento (head polimórfico via Staff)
        Teacher head = new Teacher();
        head.setName("Roberto Oliveira");
        head.setDocumentNumber("11122233344");
        head.setInstitutionalEmail("roberto@usp.br");
        head.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        head.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        head.setDepartment(savedDepartment);
        Teacher savedHead = teacherRepository.save(head);

        // savedDepartment já está gerenciado nesta transação; o dirty-checking grava o head_id.
        savedDepartment.setHead(savedHead);
        entityManager.flush();
        entityManager.clear();

        UUID departmentId = savedDepartment.getId();
        UUID headId = savedHead.getId();

        // Act — deletar o chefe; o FK head_id tem ON DELETE SET NULL
        teacherRepository.deleteById(headId);
        entityManager.flush();
        entityManager.clear();

        // Assert — o banco zerou a referência, sem violar FK nem deixar head pendurado
        Department reloaded = departmentRepository.findById(departmentId).orElseThrow();
        assertNull(reloaded.getHead());
    }
}
