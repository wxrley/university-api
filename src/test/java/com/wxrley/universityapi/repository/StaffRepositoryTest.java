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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Slice JPA ({@code @DataJpaTestWithAuditing}, em H2) do {@link StaffRepository}, focado nos derived finders
 * de unicidade usados pelas validações de serviço.
 *
 * Cada teste persiste um {@code Teacher} e um {@code Employee} (os dois subtipos JOINED de {@code Staff}, sob
 * o mesmo department/universidade montados no {@code setUp}) para provar que {@code existsByDocumentNumber} e
 * {@code existsByInstitutionalEmail} enxergam ambos os subtipos pela tabela raiz {@code staff} — ou seja, que
 * a unicidade de {@code documentNumber}/{@code institutionalEmail} é global em todo o quadro, não por subtipo.
 *
 * Cobre também as variantes {@code ...AndIdNot} usadas no update: confirmam que o próprio registro é excluído
 * da checagem (false quando o CPF/e-mail pertence ao mesmo id), mas que um conflito com outro staff de
 * subtipo diferente ainda é detectado (true).
 */
@DataJpaTestWithAuditing
class StaffRepositoryTest {

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    private Teacher savedTeacher;
    private Employee savedEmployee;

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
        Department savedDepartment = departmentRepository.save(department);

        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(savedDepartment);
        savedTeacher = teacherRepository.save(teacher);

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
    void existsByDocumentNumber_ShouldSeeBothTeacherAndEmployee() {
        assertTrue(staffRepository.existsByDocumentNumber("11122233344"));
        assertTrue(staffRepository.existsByDocumentNumber("99988877766"));
    }

    @Test
    void existsByDocumentNumber_ShouldReturnFalse_WhenCpfDoesNotExist() {
        assertFalse(staffRepository.existsByDocumentNumber("00000000000"));
    }

    @Test
    void existsByInstitutionalEmail_ShouldSeeBothTeacherAndEmployee() {
        assertTrue(staffRepository.existsByInstitutionalEmail("roberto@usp.br"));
        assertTrue(staffRepository.existsByInstitutionalEmail("paulo@usp.br"));
    }

    @Test
    void existsByInstitutionalEmail_ShouldReturnFalse_WhenEmailDoesNotExist() {
        assertFalse(staffRepository.existsByInstitutionalEmail("carla@usp.br"));
    }

    @Test
    void existsByDocumentNumberAndIdNot_ShouldReturnFalse_WhenCpfBelongsToSameRecord() {
        assertFalse(staffRepository.existsByDocumentNumberAndIdNot("11122233344", savedTeacher.getId()));
    }

    @Test
    void existsByDocumentNumberAndIdNot_ShouldReturnTrue_WhenCpfBelongsToAnotherStaff() {
        assertTrue(staffRepository.existsByDocumentNumberAndIdNot("11122233344", savedEmployee.getId()));
    }

    @Test
    void existsByInstitutionalEmailAndIdNot_ShouldReturnFalse_WhenEmailBelongsToSameRecord() {
        assertFalse(staffRepository.existsByInstitutionalEmailAndIdNot("paulo@usp.br", savedEmployee.getId()));
    }

    @Test
    void existsByInstitutionalEmailAndIdNot_ShouldReturnTrue_WhenEmailBelongsToAnotherStaff() {
        assertTrue(staffRepository.existsByInstitutionalEmailAndIdNot("paulo@usp.br", savedTeacher.getId()));
    }
}
