package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.StudentCard;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Guard anti-N+1 dos {@code @EntityGraph} das leituras paginadas, um caso para cada um dos cinco
 * repositórios que os declaram: prova, via Hibernate Statistics, que acessar as relações ToOne dos
 * resultados (department do Teacher e do Employee; department e teacher do Student; university e head do
 * Department; student do StudentCard) NÃO dispara SELECTs adicionais — porque o entity graph já as carregou
 * no mesmo SELECT.
 *
 * Com {@code open-in-view=false}, sem o graph cada acesso lazy emitiria uma query, regredindo para N+1; o
 * teste falha se a contagem de statements após o acesso for maior que a de antes. Slice em H2
 * ({@code @DataJpaTestWithAuditing}): o que importa é a FORMA do fetch (o graph), idêntica em H2 e PostgreSQL.
 */
@DataJpaTestWithAuditing
class EntityGraphFetchTest {

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private StudentCardRepository studentCardRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        University university = new University();
        university.setName("University of Sao Paulo");
        university.setAcronym("USP");
        university.setUniversityType(UniversityType.PUBLIC);
        university = universityRepository.save(university);

        Department department = new Department();
        department.setName("Department of Computing");
        department.setAcronym("DC");
        department.setUniversity(university);
        department = departmentRepository.save(department);

        // Três pares teacher/student: um N+1 (ausência do graph) apareceria como 3 SELECTs extras por relação.
        for (int i = 0; i < 3; i++) {
            Teacher teacher = new Teacher();
            teacher.setName("Teacher " + i);
            teacher.setDocumentNumber("1000000000" + i);
            teacher.setInstitutionalEmail("teacher" + i + "@usp.br");
            teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
            teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
            teacher.setDepartment(department);
            Teacher savedTeacher = teacherRepository.save(teacher);

            Student student = new Student();
            student.setName("Student " + i);
            student.setDocumentNumber("2000000000" + i);
            student.setRegistrationNumber("REG-" + i);
            student.setInstitutionalEmail("student" + i + "@usp.br");
            student.setBirthDate(LocalDate.of(2000, 1, 1));
            student.setDepartment(department);
            student.setTeacher(savedTeacher);
            studentRepository.save(student);
        }

        statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        // Esvazia o contexto de persistência para que findAll busque do banco, não do cache de 1º nível.
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void teacherFindAll_ShouldFetchDepartmentInSameQuery_NoNPlusOne() {
        statistics.clear();

        var page = teacherRepository.findAll(PageRequest.of(0, 10));
        long afterQuery = statistics.getPrepareStatementCount();

        // Tocar a relação ToOne: com o graph ela já veio carregada, então não deve emitir SELECT novo.
        page.getContent().forEach(teacher -> teacher.getDepartment().getName());
        long afterAccess = statistics.getPrepareStatementCount();

        assertEquals(afterQuery, afterAccess);
    }

    @Test
    void employeeFindAll_ShouldFetchDepartmentInSameQuery_NoNPlusOne() {
        // O setUp não semeia funcionários; três entram aqui, no mesmo departamento dos demais.
        Department department = departmentRepository.findAll().get(0);
        for (int i = 0; i < 3; i++) {
            Employee employee = new Employee();
            employee.setName("Employee " + i);
            employee.setDocumentNumber("3000000000" + i);
            employee.setInstitutionalEmail("employee" + i + "@usp.br");
            employee.setPosition(EmployeePosition.IT_ANALYST);
            employee.setContractType(EmployeeContractType.PERMANENT);
            employee.setDepartment(department);
            employeeRepository.save(employee);
        }
        entityManager.flush();
        entityManager.clear();

        statistics.clear();

        var page = employeeRepository.findAll(PageRequest.of(0, 10));
        long afterQuery = statistics.getPrepareStatementCount();

        page.getContent().forEach(employee -> employee.getDepartment().getName());
        long afterAccess = statistics.getPrepareStatementCount();

        assertEquals(afterQuery, afterAccess);
    }

    @Test
    void studentCardFindAll_ShouldFetchStudentInSameQuery_NoNPlusOne() {
        // Uma carteira para cada aluno semeado no setUp (o vínculo é 1:1).
        List<Student> students = studentRepository.findAll();
        for (int i = 0; i < students.size(); i++) {
            StudentCard card = new StudentCard();
            card.setCardNumber("CARD-" + i);
            card.setIssueDate(LocalDate.of(2024, 3, 1));
            card.setExpiryDate(LocalDate.of(2028, 3, 1));
            card.setStudent(students.get(i));
            studentCardRepository.save(card);
        }
        entityManager.flush();
        entityManager.clear();

        statistics.clear();

        var page = studentCardRepository.findAll(PageRequest.of(0, 10));
        long afterQuery = statistics.getPrepareStatementCount();

        page.getContent().forEach(card -> card.getStudent().getName());
        long afterAccess = statistics.getPrepareStatementCount();

        assertEquals(afterQuery, afterAccess);
    }

    @Test
    void departmentFindAll_ShouldFetchUniversityAndHeadInSameQuery_NoNPlusOne() {
        // O departamento do setUp nasce sem chefe; aqui entram outros três, cada um chefiado por um dos
        // professores já semeados. O head é o caso mais caro do projeto: um @ManyToOne para o supertipo
        // abstrato Staff, cuja herança JOINED obriga o fetch a resolver o subtipo concreto.
        University university = universityRepository.findAll().get(0);
        List<Teacher> teachers = teacherRepository.findAll();
        for (int i = 0; i < teachers.size(); i++) {
            Department headed = new Department();
            headed.setName("Headed Department " + i);
            headed.setAcronym("HD" + i);
            headed.setUniversity(university);
            headed.setHead(teachers.get(i));
            departmentRepository.save(headed);
        }
        entityManager.flush();
        entityManager.clear();

        statistics.clear();

        var page = departmentRepository.findAll(PageRequest.of(0, 10));
        long afterQuery = statistics.getPrepareStatementCount();

        page.getContent().forEach(department -> {
            department.getUniversity().getName();
            if (department.getHead() != null) {
                department.getHead().getName();
            }
        });
        long afterAccess = statistics.getPrepareStatementCount();

        assertEquals(afterQuery, afterAccess);
    }

    @Test
    void studentFindAll_ShouldFetchDepartmentAndTeacherInSameQuery_NoNPlusOne() {
        statistics.clear();

        var page = studentRepository.findAll(PageRequest.of(0, 10));
        long afterQuery = statistics.getPrepareStatementCount();

        page.getContent().forEach(student -> {
            student.getDepartment().getName();
            if (student.getTeacher() != null) {
                student.getTeacher().getName();
            }
        });
        long afterAccess = statistics.getPrepareStatementCount();

        assertEquals(afterQuery, afterAccess);
    }
}
