package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Teste de slice JPA ({@code @DataJpaTestWithAuditing}, em H2) do {@link StudentCardRepository}, focado nos
 * finders derivados usados pelo serviço: {@code findByStudentId} (busca da carteira pelo aluno dono) e os
 * quatro de existência usados pela validação de unicidade.
 *
 * Cobre {@code findByStudentId} (aluno com e sem carteira), {@code existsByCardNumber} (unicidade do número
 * da carteira), {@code existsByStudentId} (a garantia 1:1 de que um aluno só possui uma carteira) e suas
 * variantes {@code ...AndIdNot}, empregadas no fluxo de atualização para excluir o próprio registro — cada
 * finder é exercitado nos casos verdadeiro e falso (incluindo o {@code ...AndIdNot} apontando para outro
 * registro versus o mesmo).
 *
 * O {@code setUp} monta a cadeia completa University → Department → Teacher → Student → StudentCard porque a
 * FK obrigatória {@code student_id} da carteira exige um aluno persistido (que, por sua vez, depende de
 * departamento, universidade e orientador).
 */
@DataJpaTestWithAuditing
class StudentCardRepositoryTest {

    @Autowired
    private StudentCardRepository studentCardRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    private Student savedStudent;
    private StudentCard savedCard;

    @BeforeEach
    void setUp() {
        studentCardRepository.deleteAll();
        studentRepository.deleteAll();
        teacherRepository.deleteAll();
        departmentRepository.deleteAll();
        universityRepository.deleteAll();

        University university = new University();
        university.setName("University of Sao Paulo");
        university.setAcronym("USP");
        university.setUniversityType(UniversityType.PUBLIC);
        University savedUniversity = universityRepository.save(university);

        Department department = new Department();
        department.setName("Department of Computer Science");
        department.setAcronym("DCS");
        department.setUniversity(savedUniversity);
        Department savedDepartment = departmentRepository.save(department);

        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        Teacher savedTeacher = teacherRepository.save(teacher);

        Student student = new Student();
        student.setName("Gabriel Almeida");
        student.setDocumentNumber("12312312312");
        student.setRegistrationNumber("2024001");
        student.setInstitutionalEmail("gabriel@usp.br");
        student.setBirthDate(LocalDate.of(2000, 3, 15));
        student.setDepartment(savedDepartment);
        student.setTeacher(savedTeacher);
        savedStudent = studentRepository.save(student);

        StudentCard card = new StudentCard();
        card.setCardNumber("CARD-USP-001");
        card.setIssueDate(LocalDate.of(2024, 3, 1));
        card.setExpiryDate(LocalDate.of(2028, 3, 1));
        card.setStudent(savedStudent);
        savedCard = studentCardRepository.save(card);
    }

    @Test
    void findByStudentId_ShouldReturnCard_WhenStudentHasCard() {
        // Act & Assert
        assertTrue(studentCardRepository.findByStudentId(savedStudent.getId()).isPresent());
        assertEquals(savedCard.getId(), studentCardRepository.findByStudentId(savedStudent.getId()).get().getId());
    }

    @Test
    void findByStudentId_ShouldReturnEmpty_WhenStudentDoesNotHaveCard() {
        // Act & Assert
        assertTrue(studentCardRepository.findByStudentId(java.util.UUID.randomUUID()).isEmpty());
    }

    @Test
    void existsByCardNumber_ShouldReturnTrue_WhenCardNumberExists() {
        // Act & Assert
        assertTrue(studentCardRepository.existsByCardNumber("CARD-USP-001"));
    }

    @Test
    void existsByCardNumber_ShouldReturnFalse_WhenCardNumberDoesNotExist() {
        // Act & Assert
        assertFalse(studentCardRepository.existsByCardNumber("CARD-USP-999"));
    }

    @Test
    void existsByStudentId_ShouldReturnTrue_WhenStudentAlreadyHasCard() {
        // Act & Assert
        assertTrue(studentCardRepository.existsByStudentId(savedStudent.getId()));
    }

    @Test
    void existsByStudentId_ShouldReturnFalse_WhenStudentDoesNotHaveCard() {
        // Act & Assert
        assertFalse(studentCardRepository.existsByStudentId(java.util.UUID.randomUUID()));
    }

    @Test
    void existsByCardNumberAndIdNot_ShouldReturnFalse_WhenCardNumberBelongsToSameRecord() {
        // Act & Assert
        assertFalse(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-001", savedCard.getId()));
    }

    @Test
    void existsByCardNumberAndIdNot_ShouldReturnTrue_WhenCardNumberBelongsToAnotherRecord() {
        // Arrange
        Student anotherStudent = new Student();
        anotherStudent.setName("Marina Souza");
        anotherStudent.setDocumentNumber("32132132132");
        anotherStudent.setRegistrationNumber("2024002");
        anotherStudent.setInstitutionalEmail("marina@usp.br");
        anotherStudent.setBirthDate(LocalDate.of(2001, 5, 20));
        anotherStudent.setDepartment(savedStudent.getDepartment());
        anotherStudent.setTeacher(savedStudent.getTeacher());
        Student savedAnotherStudent = studentRepository.save(anotherStudent);

        StudentCard anotherCard = new StudentCard();
        anotherCard.setCardNumber("CARD-USP-002");
        anotherCard.setIssueDate(LocalDate.of(2024, 3, 1));
        anotherCard.setExpiryDate(LocalDate.of(2028, 3, 1));
        anotherCard.setStudent(savedAnotherStudent);
        StudentCard savedAnotherCard = studentCardRepository.save(anotherCard);

        // Act & Assert
        assertTrue(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-001", savedAnotherCard.getId()));
    }

    @Test
    void existsByStudentIdAndIdNot_ShouldReturnFalse_WhenStudentBelongsToSameRecord() {
        // Act & Assert
        assertFalse(studentCardRepository.existsByStudentIdAndIdNot(savedStudent.getId(), savedCard.getId()));
    }

    @Test
    void existsByStudentIdAndIdNot_ShouldReturnTrue_WhenStudentBelongsToAnotherRecord() {
        // Arrange
        Student anotherStudent = new Student();
        anotherStudent.setName("Marina Souza");
        anotherStudent.setDocumentNumber("32132132132");
        anotherStudent.setRegistrationNumber("2024002");
        anotherStudent.setInstitutionalEmail("marina@usp.br");
        anotherStudent.setBirthDate(LocalDate.of(2001, 5, 20));
        anotherStudent.setDepartment(savedStudent.getDepartment());
        anotherStudent.setTeacher(savedStudent.getTeacher());
        Student savedAnotherStudent = studentRepository.save(anotherStudent);

        StudentCard anotherCard = new StudentCard();
        anotherCard.setCardNumber("CARD-USP-002");
        anotherCard.setIssueDate(LocalDate.of(2024, 3, 1));
        anotherCard.setExpiryDate(LocalDate.of(2028, 3, 1));
        anotherCard.setStudent(savedAnotherStudent);
        StudentCard savedAnotherCard = studentCardRepository.save(anotherCard);

        // Act & Assert
        assertTrue(studentCardRepository.existsByStudentIdAndIdNot(savedStudent.getId(), savedAnotherCard.getId()));
    }
}
