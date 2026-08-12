package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.*;
import com.wxrley.universityapi.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Slice de persistência ({@code @DataJpaTestWithAuditing}, em H2) do {@link EmployeeRepository}.
 *
 * Exercita os finders paginados que não são consultas padrão do JPA: o derivado {@code findByDepartmentId}
 * e os dois {@code @Query} por subconsulta sobre as link entities — {@code findByTeachersId} (via
 * {@code TeacherEmployee}) e {@code findByStudentsId} (via {@code StudentEmployee}) —, cada um no caminho
 * com correspondência e no vazio (id inexistente devolve {@code Page} vazia).
 *
 * Valida também o backstop de integridade do par teacher/employee: uma 2ª inserção do mesmo vínculo (via
 * {@code teacherRepository.addEmployee}) bate na unique constraint da PK composta e estoura
 * {@code DataIntegrityViolationException} — o backstop do TOCTOU de associação. O {@code setUp} reconstrói a
 * hierarquia mínima (University → Department → Employee) a cada teste.
 */
@DataJpaTestWithAuditing
class EmployeeRepositoryTest {

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private StudentRepository studentRepository;

    private Department savedDepartment;
    private Employee savedEmployee;

    @BeforeEach
    void setUp() {
        studentRepository.deleteAll();
        teacherRepository.deleteAll();
        employeeRepository.deleteAll();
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

        Employee employee = new Employee();
        employee.setName("Paulo Mendes");
        employee.setDocumentNumber("99988877766");
        employee.setInstitutionalEmail("paulo@usp.br");
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(savedDepartment);
        savedEmployee = employeeRepository.save(employee);
    }

    @Test
    void findByDepartmentId_ShouldReturnEmployees_WhenDepartmentIdExists() {
        // Act
        Page<Employee> page = employeeRepository.findByDepartmentId(
                savedDepartment.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Paulo Mendes", page.getContent().get(0).getName());
    }

    @Test
    void findByDepartmentId_ShouldReturnEmpty_WhenDepartmentIdDoesNotExist() {
        // Act
        Page<Employee> page = employeeRepository.findByDepartmentId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void findByTeachersId_ShouldReturnEmployees_WhenTeacherIdExists() {
        // Arrange
        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        Teacher savedTeacher = teacherRepository.saveAndFlush(teacher);
        teacherRepository.addEmployee(savedTeacher.getId(), savedEmployee.getId());

        // Act
        Page<Employee> page = employeeRepository.findByTeachersId(
                savedTeacher.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Paulo Mendes", page.getContent().get(0).getName());
    }

    @Test
    void findByTeachersId_ShouldReturnEmpty_WhenTeacherIdDoesNotExist() {
        // Act
        Page<Employee> page = employeeRepository.findByTeachersId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void findByStudentsId_ShouldReturnEmployees_WhenStudentIdExists() {
        // Arrange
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
        Student savedStudent = studentRepository.saveAndFlush(student);
        studentRepository.addEmployee(savedStudent.getId(), savedEmployee.getId());

        // Act
        Page<Employee> page = employeeRepository.findByStudentsId(
                savedStudent.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Paulo Mendes", page.getContent().get(0).getName());
    }

    @Test
    void findByStudentsId_ShouldReturnEmpty_WhenStudentIdDoesNotExist() {
        // Act
        Page<Employee> page = employeeRepository.findByStudentsId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void teacherEmployeeAssociation_ShouldRejectDuplicate_ViaUniqueConstraint() {
        // Arrange
        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        Teacher savedTeacher = teacherRepository.save(teacher);

        teacherRepository.addEmployee(savedTeacher.getId(), savedEmployee.getId());

        // Act & Assert — a 2a inserção do mesmo par viola a unique constraint (backstop do TOCTOU de associação)
        assertThrows(DataIntegrityViolationException.class,
                () -> teacherRepository.addEmployee(savedTeacher.getId(), savedEmployee.getId()));
    }
}
