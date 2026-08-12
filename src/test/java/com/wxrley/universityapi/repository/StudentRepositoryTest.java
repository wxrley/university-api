package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.*;
import com.wxrley.universityapi.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Testes de slice JPA ({@code @DataJpaTestWithAuditing}, em H2) do {@link StudentRepository}.
 *
 * Cada teste parte de um cenário reconstruído no {@code setUp} — universidade, departamento, professor e um
 * aluno ("Gabriel Almeida") de fato persistidos — para exercitar as queries do repositório contra dados
 * reais, não mocks.
 *
 * Cobre os derived finders de unicidade ({@code existsByDocumentNumber}, {@code existsByRegistrationNumber},
 * {@code existsByInstitutionalEmail}) e suas variantes {@code ...AndIdNot}, usadas na validação de update
 * para ignorar o próprio registro; e as consultas paginadas com {@code @EntityGraph} {@code findByDepartmentId},
 * {@code findByTeacherId} e {@code findByEmployeesId} — esta última uma subconsulta sobre a entidade-elo
 * {@code StudentEmployee}, cuja associação é criada via {@code addEmployee} antes da leitura.
 */
@DataJpaTestWithAuditing
class StudentRepositoryTest {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    private Department savedDepartment;
    private Teacher savedTeacher;
    private Student savedStudent;

    @BeforeEach
    void setUp() {
        studentRepository.deleteAll();
        employeeRepository.deleteAll();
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
        savedDepartment = departmentRepository.save(department);

        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        savedTeacher = teacherRepository.save(teacher);

        Student student = new Student();
        student.setName("Gabriel Almeida");
        student.setDocumentNumber("12312312312");
        student.setRegistrationNumber("2024001");
        student.setInstitutionalEmail("gabriel@usp.br");
        student.setBirthDate(LocalDate.of(2000, 3, 15));
        student.setDepartment(savedDepartment);
        student.setTeacher(savedTeacher);
        savedStudent = studentRepository.save(student);
    }

    @Test
    void existsByDocumentNumber_ShouldReturnTrue_WhenCpfExists() {
        // Act & Assert
        assertTrue(studentRepository.existsByDocumentNumber("12312312312"));
    }

    @Test
    void existsByDocumentNumber_ShouldReturnFalse_WhenCpfDoesNotExist() {
        // Act & Assert
        assertFalse(studentRepository.existsByDocumentNumber("32132132132"));
    }

    @Test
    void existsByRegistrationNumber_ShouldReturnTrue_WhenRegistrationExists() {
        // Act & Assert
        assertTrue(studentRepository.existsByRegistrationNumber("2024001"));
    }

    @Test
    void existsByRegistrationNumber_ShouldReturnFalse_WhenRegistrationDoesNotExist() {
        // Act & Assert
        assertFalse(studentRepository.existsByRegistrationNumber("2024002"));
    }

    @Test
    void existsByInstitutionalEmail_ShouldReturnTrue_WhenEmailExists() {
        // Act & Assert
        assertTrue(studentRepository.existsByInstitutionalEmail("gabriel@usp.br"));
    }

    @Test
    void existsByInstitutionalEmail_ShouldReturnFalse_WhenEmailDoesNotExist() {
        // Act & Assert
        assertFalse(studentRepository.existsByInstitutionalEmail("marina@usp.br"));
    }

    @Test
    void existsByDocumentNumberAndIdNot_ShouldReturnFalse_WhenCpfBelongsToSameRecord() {
        // Act & Assert
        assertFalse(studentRepository.existsByDocumentNumberAndIdNot("12312312312", savedStudent.getId()));
    }

    @Test
    void existsByDocumentNumberAndIdNot_ShouldReturnTrue_WhenCpfBelongsToAnotherRecord() {
        // Arrange
        Student another = new Student();
        another.setName("Marina Souza");
        another.setDocumentNumber("32132132132");
        another.setRegistrationNumber("2024002");
        another.setInstitutionalEmail("marina@usp.br");
        another.setBirthDate(LocalDate.of(2001, 5, 20));
        another.setDepartment(savedDepartment);
        another.setTeacher(savedTeacher);
        Student savedAnother = studentRepository.save(another);

        // Act & Assert
        assertTrue(studentRepository.existsByDocumentNumberAndIdNot("12312312312", savedAnother.getId()));
    }

    @Test
    void existsByRegistrationNumberAndIdNot_ShouldReturnFalse_WhenRegistrationBelongsToSameRecord() {
        // Act & Assert
        assertFalse(studentRepository.existsByRegistrationNumberAndIdNot("2024001", savedStudent.getId()));
    }

    @Test
    void existsByRegistrationNumberAndIdNot_ShouldReturnTrue_WhenRegistrationBelongsToAnotherRecord() {
        // Arrange
        Student another = new Student();
        another.setName("Marina Souza");
        another.setDocumentNumber("32132132132");
        another.setRegistrationNumber("2024002");
        another.setInstitutionalEmail("marina@usp.br");
        another.setBirthDate(LocalDate.of(2001, 5, 20));
        another.setDepartment(savedDepartment);
        another.setTeacher(savedTeacher);
        Student savedAnother = studentRepository.save(another);

        // Act & Assert
        assertTrue(studentRepository.existsByRegistrationNumberAndIdNot("2024001", savedAnother.getId()));
    }

    @Test
    void existsByInstitutionalEmailAndIdNot_ShouldReturnFalse_WhenEmailBelongsToSameRecord() {
        // Act & Assert
        assertFalse(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", savedStudent.getId()));
    }

    @Test
    void existsByInstitutionalEmailAndIdNot_ShouldReturnTrue_WhenEmailBelongsToAnotherRecord() {
        // Arrange
        Student another = new Student();
        another.setName("Marina Souza");
        another.setDocumentNumber("32132132132");
        another.setRegistrationNumber("2024002");
        another.setInstitutionalEmail("marina@usp.br");
        another.setBirthDate(LocalDate.of(2001, 5, 20));
        another.setDepartment(savedDepartment);
        another.setTeacher(savedTeacher);
        Student savedAnother = studentRepository.save(another);

        // Act & Assert
        assertTrue(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", savedAnother.getId()));
    }

    @Test
    void findByDepartmentId_ShouldReturnStudents_WhenDepartmentIdExists() {
        // Act
        Page<Student> page = studentRepository.findByDepartmentId(
                savedDepartment.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Gabriel Almeida", page.getContent().get(0).getName());
    }

    @Test
    void findByDepartmentId_ShouldReturnEmpty_WhenDepartmentIdDoesNotExist() {
        // Act
        Page<Student> page = studentRepository.findByDepartmentId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void findByTeacherId_ShouldReturnStudents_WhenTeacherIdExists() {
        // Act
        Page<Student> page = studentRepository.findByTeacherId(
                savedTeacher.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Gabriel Almeida", page.getContent().get(0).getName());
    }

    @Test
    void findByTeacherId_ShouldReturnEmpty_WhenTeacherIdDoesNotExist() {
        // Act
        Page<Student> page = studentRepository.findByTeacherId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void findByEmployeesId_ShouldReturnStudents_WhenEmployeeIdExists() {
        // Arrange
        Employee employee = new Employee();
        employee.setName("Paulo Mendes");
        employee.setDocumentNumber("99988877766");
        employee.setInstitutionalEmail("paulo@usp.br");
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(savedDepartment);
        Employee savedEmployee = employeeRepository.saveAndFlush(employee);

        studentRepository.addEmployee(savedStudent.getId(), savedEmployee.getId());

        // Act
        Page<Student> page = studentRepository.findByEmployeesId(
                savedEmployee.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Gabriel Almeida", page.getContent().get(0).getName());
    }

    @Test
    void findByEmployeesId_ShouldReturnEmpty_WhenEmployeeIdDoesNotExist() {
        // Act
        Page<Student> page = studentRepository.findByEmployeesId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }
}
