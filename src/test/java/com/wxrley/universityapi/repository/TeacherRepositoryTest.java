package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Teste de slice JPA ({@code @DataJpaTestWithAuditing}, em H2) do {@link TeacherRepository}, focado nas
 * consultas paginadas {@code findByDepartmentId(UUID, Pageable)} e {@code findByEmployeesId(UUID, Pageable)}
 * — esta última uma subconsulta sobre a entidade-elo {@code TeacherEmployee}, cuja associação é criada via
 * {@code addEmployee} antes da leitura.
 *
 * O {@code setUp} limpa as tabelas e monta a cadeia obrigatória University → Department → Teacher (a FK
 * {@code department} de Teacher é {@code nullable=false} e Teacher é subtipo JOINED de {@code Staff}),
 * persistindo um único professor no departamento de referência.
 *
 * Cada finder cobre o caminho de acerto (retorna o professor semeado, com total e nome conferidos) e o
 * caminho vazio (um id inexistente devolve uma página vazia). Um terceiro caso exercita a ordenação que o
 * {@code PageableUtils} entrega aos repositórios — propriedade de negócio mais o id como desempate — sobre a
 * consulta mais complexa do projeto.
 */
@DataJpaTestWithAuditing
class TeacherRepositoryTest {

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

    @BeforeEach
    void setUp() {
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

        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        savedTeacher = teacherRepository.save(teacher);
    }

    @Test
    void findByDepartmentId_ShouldReturnTeachers_WhenDepartmentIdExists() {
        // Act
        Page<Teacher> page = teacherRepository.findByDepartmentId(
                savedDepartment.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Roberto Oliveira", page.getContent().get(0).getName());
    }

    @Test
    void findByDepartmentId_ShouldReturnEmpty_WhenDepartmentIdDoesNotExist() {
        // Act
        Page<Teacher> page = teacherRepository.findByDepartmentId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }

    @Test
    void findByEmployeesId_ShouldReturnTeachers_WhenEmployeeIdExists() {
        // Arrange
        Employee employee = new Employee();
        employee.setName("Paulo Mendes");
        employee.setDocumentNumber("99988877766");
        employee.setInstitutionalEmail("paulo@usp.br");
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(savedDepartment);
        Employee savedEmployee = employeeRepository.saveAndFlush(employee);

        teacherRepository.addEmployee(savedTeacher.getId(), savedEmployee.getId());

        // Act
        Page<Teacher> page = teacherRepository.findByEmployeesId(
                savedEmployee.getId(), PageRequest.of(0, 10));

        // Assert
        assertFalse(page.isEmpty());
        assertEquals(1, page.getTotalElements());
        assertEquals("Roberto Oliveira", page.getContent().get(0).getName());
    }

    @Test
    void findByEmployeesId_ShouldApplySortWithTiebreaker_WhenPageableIsSorted() {
        // Arrange — dois professores ligados ao mesmo funcionário, para a ordem ser observável
        Employee employee = new Employee();
        employee.setName("Paulo Mendes");
        employee.setDocumentNumber("99988877766");
        employee.setInstitutionalEmail("paulo@usp.br");
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(savedDepartment);
        Employee savedEmployee = employeeRepository.saveAndFlush(employee);

        Teacher other = new Teacher();
        other.setName("Ana Souza");
        other.setDocumentNumber("55566677788");
        other.setInstitutionalEmail("ana@usp.br");
        other.setAcademicDegree(TeacherAcademicDegree.MASTER);
        other.setWorkSchedule(TeacherWorkSchedule.FORTY_HOURS);
        other.setDepartment(savedDepartment);
        Teacher savedOther = teacherRepository.saveAndFlush(other);

        teacherRepository.addEmployee(savedTeacher.getId(), savedEmployee.getId());
        teacherRepository.addEmployee(savedOther.getId(), savedEmployee.getId());

        // Act — a ordenação que o PageableUtils entrega a todo repositório paginado. Esta consulta é a mais
        // complexa do projeto (@Query com subconsulta + @EntityGraph + Pageable), então é onde uma ordenação
        // que o JPQL não aceitasse apareceria primeiro.
        Page<Teacher> page = teacherRepository.findByEmployeesId(savedEmployee.getId(),
                PageRequest.of(0, 10, Sort.by("name").and(Sort.by("id").ascending())));

        // Assert
        assertEquals(2, page.getTotalElements());
        assertEquals("Ana Souza", page.getContent().get(0).getName());
        assertEquals("Roberto Oliveira", page.getContent().get(1).getName());
    }

    @Test
    void findByEmployeesId_ShouldReturnEmpty_WhenEmployeeIdDoesNotExist() {
        // Act
        Page<Teacher> page = teacherRepository.findByEmployeesId(
                java.util.UUID.randomUUID(), PageRequest.of(0, 10));

        // Assert
        assertTrue(page.isEmpty());
    }
}
