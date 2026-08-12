package com.wxrley.universityapi.integration;

import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Prova, no PostgreSQL real, que os CHECK de enum da V1 — a que o Hibernate validate é cego — coincidem com
 * os enums nas DUAS direções, fechando o hazard de drift que a própria V1 documenta: um CHECK ausente ou
 * desatualizado passaria pelo validate sem aviso.
 *
 * Os testes de rejeição persistem uma linha VÁLIDA via repositório e então forçam, por UPDATE nativo, um
 * valor inválido na coluna; o banco rejeita com SQLState 23514, que o JdbcTemplate traduz para
 * DataIntegrityViolationException (o mesmo tipo que o GlobalExceptionHandler converte em 409). O UPDATE (em
 * vez de um INSERT nativo completo) isola a violação no CHECK, sem reconstruir as demais colunas e FKs.
 *
 * Os testes de aceitação cobrem a direção oposta — e é ela que o drift real toma: uma constante nova no enum
 * sem o ALTER correspondente no CHECK atravessaria a suíte inteira e só apareceria em produção, como 409
 * numa requisição legítima.
 *
 * {@code @Transactional} dá rollback por teste, mantendo limpo o container compartilhado pela base.
 */
@Transactional
class EnumCheckConstraintIT extends AbstractPostgresIT {

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private University university;
    private Department department;

    @BeforeEach
    void setUp() {
        University u = new University();
        u.setName("Federal University of Rio de Janeiro");
        u.setAcronym("UFRJ");
        u.setUniversityType(UniversityType.PUBLIC);
        university = universityRepository.saveAndFlush(u);

        Department d = new Department();
        d.setName("Department of Computing");
        d.setAcronym("DC");
        d.setUniversity(university);
        department = departmentRepository.saveAndFlush(d);
    }

    @Test
    void universityType_ShouldRejectValueOutsideCheck() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE university SET university_type = 'INVALID' WHERE id = ?", university.getId()));
    }

    @Test
    void teacherAcademicDegree_ShouldRejectValueOutsideCheck() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("11111111111", "t-deg@ufrj.br"));

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE teacher SET academic_degree = 'INVALID' WHERE id = ?", teacher.getId()));
    }

    @Test
    void teacherWorkSchedule_ShouldRejectValueOutsideCheck() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("11111111112", "t-sch@ufrj.br"));

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE teacher SET work_schedule = 'INVALID' WHERE id = ?", teacher.getId()));
    }

    @Test
    void employeeContractType_ShouldRejectValueOutsideCheck() {
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("22222222221", "e-ct@ufrj.br"));

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE employee SET contract_type = 'INVALID' WHERE id = ?", employee.getId()));
    }

    @Test
    void employeePosition_ShouldRejectValueOutsideCheck() {
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("22222222222", "e-pos@ufrj.br"));

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE employee SET position = 'INVALID' WHERE id = ?", employee.getId()));
    }

    @Test
    void userRole_ShouldRejectValueOutsideCheck() {
        User user = new User();
        user.setUsername("check-role-user");
        user.setPassword("irrelevant-hash");
        user.setRole(UserRole.USER);
        User saved = userRepository.saveAndFlush(user);

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE users SET role = 'INVALID' WHERE id = ?", saved.getId()));
    }

    @Test
    void universityType_ShouldAcceptEveryEnumConstant() {
        assertEveryConstantIsAccepted("UPDATE university SET university_type = ? WHERE id = ?",
                university.getId(), UniversityType.values());
    }

    @Test
    void teacherAcademicDegree_ShouldAcceptEveryEnumConstant() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("11111111113", "t-deg-all@ufrj.br"));

        assertEveryConstantIsAccepted("UPDATE teacher SET academic_degree = ? WHERE id = ?",
                teacher.getId(), TeacherAcademicDegree.values());
    }

    @Test
    void teacherWorkSchedule_ShouldAcceptEveryEnumConstant() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("11111111114", "t-sch-all@ufrj.br"));

        assertEveryConstantIsAccepted("UPDATE teacher SET work_schedule = ? WHERE id = ?",
                teacher.getId(), TeacherWorkSchedule.values());
    }

    @Test
    void employeeContractType_ShouldAcceptEveryEnumConstant() {
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("22222222223", "e-ct-all@ufrj.br"));

        assertEveryConstantIsAccepted("UPDATE employee SET contract_type = ? WHERE id = ?",
                employee.getId(), EmployeeContractType.values());
    }

    @Test
    void employeePosition_ShouldAcceptEveryEnumConstant() {
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("22222222224", "e-pos-all@ufrj.br"));

        assertEveryConstantIsAccepted("UPDATE employee SET position = ? WHERE id = ?",
                employee.getId(), EmployeePosition.values());
    }

    @Test
    void userRole_ShouldAcceptEveryEnumConstant() {
        User user = new User();
        user.setUsername("check-role-all-user");
        user.setPassword("irrelevant-hash");
        user.setRole(UserRole.USER);
        User saved = userRepository.saveAndFlush(user);

        assertEveryConstantIsAccepted("UPDATE users SET role = ? WHERE id = ?",
                saved.getId(), UserRole.values());
    }

    /**
     * Grava uma a uma todas as constantes do enum na coluna e falha se o banco recusar alguma — o CHECK
     * precisa conter o conjunto inteiro, não um subconjunto.
     */
    private void assertEveryConstantIsAccepted(String updateSql, UUID id, Enum<?>[] constants) {
        for (Enum<?> constant : constants) {
            assertDoesNotThrow(() -> jdbcTemplate.update(updateSql, constant.name(), id),
                    "The CHECK rejected '" + constant.name() + "', a constant the enum declares");
        }
    }

    private Teacher buildTeacher(String documentNumber, String email) {
        Teacher teacher = new Teacher();
        teacher.setName("Teacher " + documentNumber);
        teacher.setDocumentNumber(documentNumber);
        teacher.setInstitutionalEmail(email);
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(department);
        return teacher;
    }

    private Employee buildEmployee(String documentNumber, String email) {
        Employee employee = new Employee();
        employee.setName("Employee " + documentNumber);
        employee.setDocumentNumber(documentNumber);
        employee.setInstitutionalEmail(email);
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(department);
        return employee;
    }
}
