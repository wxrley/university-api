package com.wxrley.universityapi.integration;

import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.StudentCard;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StudentCardRepository;
import com.wxrley.universityapi.repository.StudentRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Comportamentos garantidos pelo schema do PostgreSQL que o H2 dos slices não reproduz com fidelidade:
 * o backstop de unicidade das M2M (insert duplicado vira 23505), o ON DELETE SET NULL do chefe de
 * departamento, o ON DELETE CASCADE da carteira do estudante (deletar o aluno apaga a student_card) e a
 * unicidade global de document_number na herança JOINED (tabela staff compartilhada entre Teacher e
 * Employee).
 *
 * Cada teste roda em transação com rollback ({@code @Transactional}), mantendo limpo o container
 * compartilhado pela base. As violações de constraint são verificadas através de chamadas de
 * repositório (saveAndFlush / consultas nativas), pois é o proxy do repositório que traduz a exceção
 * do banco para {@code DataIntegrityViolationException} — o mesmo tipo que o GlobalExceptionHandler
 * converte em 409 em producao.
 */
@Transactional
class DatabaseBehaviorIT extends AbstractPostgresIT {

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private StudentCardRepository studentCardRepository;

    @Autowired
    private UserRepository userRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Department department;

    @BeforeEach
    void setUp() {
        University university = new University();
        university.setName("Federal University of Rio de Janeiro");
        university.setAcronym("UFRJ");
        university.setUniversityType(UniversityType.PUBLIC);
        university = universityRepository.save(university);

        Department dept = new Department();
        dept.setName("Department of Computing");
        dept.setAcronym("DC");
        dept.setUniversity(university);
        department = departmentRepository.saveAndFlush(dept);
    }

    @Test
    void addingDuplicateAssociation_ShouldThrowDataIntegrityViolation_ViaUniqueConstraint() {
        // Os inserts precisam estar no banco antes do INSERT nativo na tabela de juncao (FKs).
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("11111111111", "t1@ufrj.br"));
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("22222222222", "e1@ufrj.br"));

        teacherRepository.addEmployee(teacher.getId(), employee.getId());

        // A segunda associação do mesmo par viola a PK composta teacher_employee_pkey (23505).
        assertThrows(DataIntegrityViolationException.class,
                () -> teacherRepository.addEmployee(teacher.getId(), employee.getId()));
    }

    @Test
    void deletingHeadStaff_ShouldNullDepartmentHead_ViaOnDeleteSetNull() {
        Teacher head = teacherRepository.saveAndFlush(buildTeacher("33333333333", "head@ufrj.br"));
        department.setHead(head);
        entityManager.flush();
        entityManager.clear();

        UUID departmentId = department.getId();

        teacherRepository.deleteById(head.getId());
        entityManager.flush();
        entityManager.clear();

        Department reloaded = departmentRepository.findById(departmentId).orElseThrow();
        assertNull(reloaded.getHead());
    }

    @Test
    void deletingStudent_ShouldCascadeDeleteStudentCard_ViaOnDeleteCascade() {
        Teacher advisor = teacherRepository.saveAndFlush(buildTeacher("55555555555", "advisor@ufrj.br"));
        Student student = studentRepository.saveAndFlush(buildStudent(advisor));
        StudentCard card = studentCardRepository.saveAndFlush(buildCard(student));
        UUID cardId = card.getId();
        entityManager.flush();
        entityManager.clear();

        // Deletar o aluno aciona o ON DELETE CASCADE da FK student_card.student_id: o banco apaga a carteira.
        studentRepository.deleteById(student.getId());
        entityManager.flush();
        entityManager.clear();

        assertTrue(studentCardRepository.findById(cardId).isEmpty());
    }

    @Test
    void deletingAdvisorTeacher_ShouldNullStudentTeacher_ViaOnDeleteSetNull() {
        Teacher advisor = teacherRepository.saveAndFlush(buildTeacher("77777777777", "advisor2@ufrj.br"));
        Student student = studentRepository.saveAndFlush(buildStudent(advisor));
        UUID studentId = student.getId();
        entityManager.flush();
        entityManager.clear();

        // Deletar o orientador aciona o ON DELETE SET NULL da FK student.teacher_id: o aluno sobrevive sem teacher.
        teacherRepository.deleteById(advisor.getId());
        entityManager.flush();
        entityManager.clear();

        Student reloaded = studentRepository.findById(studentId).orElseThrow();
        assertNull(reloaded.getTeacher());
    }

    @Test
    void deletingEmployee_ShouldCascadeRemoveItsM2MAssociations_ViaOnDeleteCascade() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("20000000001", "m2m-t1@ufrj.br"));
        Student student = studentRepository.saveAndFlush(buildStudent(teacher));
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("20000000002", "m2m-e1@ufrj.br"));
        teacherRepository.addEmployee(teacher.getId(), employee.getId());
        studentRepository.addEmployee(student.getId(), employee.getId());
        entityManager.flush();
        entityManager.clear();

        employeeRepository.deleteById(employee.getId());
        entityManager.flush();
        entityManager.clear();

        // ON DELETE CASCADE das FKs *_employee.employee_id: as associações somem; teacher e student sobrevivem.
        assertFalse(teacherRepository.existsEmployeeAssociation(teacher.getId(), employee.getId()));
        assertFalse(studentRepository.existsEmployeeAssociation(student.getId(), employee.getId()));
        assertTrue(teacherRepository.existsById(teacher.getId()));
        assertTrue(studentRepository.existsById(student.getId()));
    }

    @Test
    void deletingTeacher_ShouldCascadeRemoveItsEmployeeAssociation_ViaOnDeleteCascade() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("20000000003", "m2m-t2@ufrj.br"));
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("20000000004", "m2m-e2@ufrj.br"));
        teacherRepository.addEmployee(teacher.getId(), employee.getId());
        entityManager.flush();
        entityManager.clear();

        teacherRepository.deleteById(teacher.getId());
        entityManager.flush();
        entityManager.clear();

        // ON DELETE CASCADE da FK teacher_employee.teacher_id: a associação some; o employee sobrevive.
        assertFalse(teacherRepository.existsEmployeeAssociation(teacher.getId(), employee.getId()));
        assertTrue(employeeRepository.existsById(employee.getId()));
    }

    @Test
    void deletingStudent_ShouldCascadeRemoveItsEmployeeAssociation_ViaOnDeleteCascade() {
        Teacher advisor = teacherRepository.saveAndFlush(buildTeacher("20000000005", "m2m-t3@ufrj.br"));
        Student student = studentRepository.saveAndFlush(buildStudent(advisor));
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("20000000006", "m2m-e3@ufrj.br"));
        studentRepository.addEmployee(student.getId(), employee.getId());
        entityManager.flush();
        entityManager.clear();

        studentRepository.deleteById(student.getId());
        entityManager.flush();
        entityManager.clear();

        // ON DELETE CASCADE da FK student_employee.student_id: a associação some; o employee sobrevive.
        assertFalse(studentRepository.existsEmployeeAssociation(student.getId(), employee.getId()));
        assertTrue(employeeRepository.existsById(employee.getId()));
    }

    @Test
    void savingDuplicateDocumentNumber_ShouldThrowDataIntegrityViolation_AcrossJoinedStaffSubtypes() {
        // Emails distintos para isolar a violação na coluna document_number, comum a tabela staff.
        teacherRepository.saveAndFlush(buildTeacher("44444444444", "teacher@ufrj.br"));

        assertThrows(DataIntegrityViolationException.class,
                () -> employeeRepository.saveAndFlush(buildEmployee("44444444444", "employee@ufrj.br")));
    }

    @Test
    void removingAssociation_ShouldDeleteOnlyTheLinkRow_ViaNativeRemoveEmployee() {
        Teacher teacher = teacherRepository.saveAndFlush(buildTeacher("30000000001", "rm-t@ufrj.br"));
        Employee employee = employeeRepository.saveAndFlush(buildEmployee("30000000002", "rm-e@ufrj.br"));
        teacherRepository.addEmployee(teacher.getId(), employee.getId());

        // DELETE nativo da link entity (removeEmployee): some só a associação; teacher e employee sobrevivem.
        teacherRepository.removeEmployee(teacher.getId(), employee.getId());

        assertFalse(teacherRepository.existsEmployeeAssociation(teacher.getId(), employee.getId()));
        assertTrue(teacherRepository.existsById(teacher.getId()));
        assertTrue(employeeRepository.existsById(employee.getId()));
    }

    @Test
    void savingDuplicateUniversityAcronym_ShouldThrowDataIntegrityViolation() {
        // O setUp já criou uma university com acronym "UFRJ"; outra com o mesmo acronym viola o unique.
        University other = new University();
        other.setName("State University");
        other.setAcronym("UFRJ");
        other.setUniversityType(UniversityType.PRIVATE);

        assertThrows(DataIntegrityViolationException.class,
                () -> universityRepository.saveAndFlush(other));
    }

    @Test
    void savingDuplicateRegistrationNumber_ShouldThrowDataIntegrityViolation() {
        Teacher advisor = teacherRepository.saveAndFlush(buildTeacher("30000000010", "reg-adv@ufrj.br"));
        studentRepository.saveAndFlush(buildStudent(advisor, "30000000011", "s-reg-1@ufrj.br", "REG-DUP"));

        // document_number e email distintos isolam a violação na coluna registration_number.
        Student duplicate = buildStudent(advisor, "30000000012", "s-reg-2@ufrj.br", "REG-DUP");
        assertThrows(DataIntegrityViolationException.class,
                () -> studentRepository.saveAndFlush(duplicate));
    }

    @Test
    void savingDuplicateCardNumber_ShouldThrowDataIntegrityViolation() {
        Teacher advisor = teacherRepository.saveAndFlush(buildTeacher("30000000020", "card-adv@ufrj.br"));
        Student studentA = studentRepository.saveAndFlush(buildStudent(advisor, "30000000021", "s-card-1@ufrj.br", "REG-CARD-1"));
        Student studentB = studentRepository.saveAndFlush(buildStudent(advisor, "30000000022", "s-card-2@ufrj.br", "REG-CARD-2"));
        studentCardRepository.saveAndFlush(buildCard(studentA, "CARD-DUP"));

        // Alunos distintos (student_id distinto) isolam a violação na coluna card_number.
        assertThrows(DataIntegrityViolationException.class,
                () -> studentCardRepository.saveAndFlush(buildCard(studentB, "CARD-DUP")));
    }

    @Test
    void savingDuplicateUsername_ShouldThrowDataIntegrityViolation() {
        userRepository.saveAndFlush(buildUser("dup-user", UserRole.USER));

        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(buildUser("dup-user", UserRole.ADMIN)));
    }

    @Test
    void findByRoleWithLock_ShouldRunSelectForUpdate_AgainstRealPostgres() {
        userRepository.saveAndFlush(buildUser("lock-admin", UserRole.ADMIN));

        // Executa o SELECT ... FOR UPDATE (lock pessimista da invariante "≥1 admin") no PostgreSQL real;
        // o H2 dos slices não reproduz a semântica do FOR UPDATE.
        List<User> admins = userRepository.findByRoleWithLock(UserRole.ADMIN);

        assertFalse(admins.isEmpty());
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

    private Student buildStudent(Teacher advisor) {
        return buildStudent(advisor, "66666666666", "student@ufrj.br", "2024001");
    }

    private Student buildStudent(Teacher advisor, String documentNumber, String email, String registrationNumber) {
        Student student = new Student();
        student.setName("Student " + registrationNumber);
        student.setDocumentNumber(documentNumber);
        student.setRegistrationNumber(registrationNumber);
        student.setInstitutionalEmail(email);
        student.setBirthDate(LocalDate.of(2000, 1, 1));
        student.setDepartment(department);
        student.setTeacher(advisor);
        return student;
    }

    private StudentCard buildCard(Student student) {
        return buildCard(student, "CARD-0001");
    }

    private StudentCard buildCard(Student student, String cardNumber) {
        StudentCard card = new StudentCard();
        card.setCardNumber(cardNumber);
        card.setIssueDate(LocalDate.of(2024, 1, 1));
        card.setExpiryDate(LocalDate.of(2028, 1, 1));
        card.setStudent(student);
        return card;
    }

    private User buildUser(String username, UserRole role) {
        User user = new User();
        user.setUsername(username);
        user.setPassword("irrelevant-hash");
        user.setRole(role);
        return user;
    }
}
