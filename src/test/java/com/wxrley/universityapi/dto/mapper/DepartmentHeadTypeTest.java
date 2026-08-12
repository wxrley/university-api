package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.StaffType;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Staff;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.UniversityRepository;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Prova que o {@code headType} do {@link DepartmentMapper} classifica o chefe do departamento no subtipo
 * certo da herança JOINED — {@code Teacher} vira {@code TEACHER}, {@code Employee} vira {@code EMPLOYEE} —
 * e que a classificação sobrevive ao proxy LAZY.
 *
 * O caso do proxy é o que justifica o teste existir. O {@code Department.head} é um {@code @ManyToOne} LAZY
 * para a classe abstrata {@code Staff}: um proxy dela não é instância de {@code Teacher} nem de
 * {@code Employee}, então um {@code instanceof} no lugar do {@code Hibernate.getClass} devolveria a
 * categoria errada — em silêncio, e só nos caminhos que chegam ao mapper sem o {@code @EntityGraph} do
 * repositório. Aqui os dois caminhos são exercitados lado a lado: pelo repositório (com entity graph) e
 * pelo {@code TestEntityManager} (sem ele, portanto com proxy).
 *
 * Usa o {@code DepartmentMapperImpl} gerado pelo MapStruct, importado no slice porque o
 * {@code @DataJpaTest} carrega só a infraestrutura JPA e não registra os mappers.
 */
@DataJpaTestWithAuditing
@Import(DepartmentMapperImpl.class)
class DepartmentHeadTypeTest {

    @Autowired
    private DepartmentMapper departmentMapper;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private TestEntityManager entityManager;

    private University savedUniversity;
    private Department savedDepartment;

    @BeforeEach
    void setUp() {
        University university = new University();
        university.setName("University of Sao Paulo");
        university.setAcronym("USP");
        university.setUniversityType(UniversityType.PUBLIC);
        savedUniversity = universityRepository.save(university);

        Department department = new Department();
        department.setName("Computer Science");
        department.setAcronym("CS");
        department.setAcademicUnit("Institute of Mathematics");
        department.setContactEmail("cs@usp.br");
        department.setUniversity(savedUniversity);
        savedDepartment = departmentRepository.save(department);
    }

    @Test
    void headType_ShouldBeTeacher_WhenTheHeadIsATeacher() {
        assertEquals(StaffType.TEACHER, headTypeAfterAssigning(teacher()));
    }

    @Test
    void headType_ShouldBeEmployee_WhenTheHeadIsAnEmployee() {
        assertEquals(StaffType.EMPLOYEE, headTypeAfterAssigning(employee()));
    }

    @Test
    void headType_ShouldBeNull_WhenTheDepartmentHasNoHead() {
        // O chefe é opcional: sem ele, os três campos do chefe saem nulos juntos.
        var responseDTO = departmentMapper.toResponseDTO(
                departmentRepository.findById(savedDepartment.getId()).orElseThrow());

        assertNull(responseDTO.getHeadType());
        assertNull(responseDTO.getHeadId());
        assertNull(responseDTO.getHeadName());
    }

    @Test
    void headType_ShouldSurviveTheLazyProxy_WhenTheDepartmentComesWithoutTheEntityGraph() {
        UUID departmentId = assignHead(teacher());

        // find() do EntityManager não aplica o @EntityGraph que o repositório declara, então o head chega
        // como proxy não inicializado da classe abstrata Staff — o cenário em que o instanceof erra.
        Department department = entityManager.find(Department.class, departmentId);
        assertFalse(Hibernate.isInitialized(department.getHead()), "expected an uninitialized proxy");

        assertEquals(StaffType.TEACHER, departmentMapper.toResponseDTO(department).getHeadType());
    }

    private StaffType headTypeAfterAssigning(Staff head) {
        UUID departmentId = assignHead(head);

        Department department = departmentRepository.findById(departmentId).orElseThrow();
        return departmentMapper.toResponseDTO(department).getHeadType();
    }

    // Grava o chefe e esvazia o contexto de persistência, para a leitura seguinte vir do banco em vez de
    // devolver a instância que este método deixou em memória — é a releitura que produz o proxy ou a
    // instância concreta, que é justamente o que está sob teste. O flush precede o clear porque o slice é
    // transacional: sem ele, os INSERTs pendentes seriam descartados junto com o contexto.
    private UUID assignHead(Staff head) {
        entityManager.persist(head);
        savedDepartment.setHead(head);
        UUID departmentId = departmentRepository.save(savedDepartment).getId();

        entityManager.flush();
        entityManager.clear();
        return departmentId;
    }

    private Teacher teacher() {
        Teacher teacher = new Teacher();
        teacher.setName("Ana Souza");
        teacher.setDocumentNumber("52998224725");
        teacher.setInstitutionalEmail("ana.souza@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.FORTY_HOURS);
        teacher.setDepartment(savedDepartment);
        return teacher;
    }

    private Employee employee() {
        Employee employee = new Employee();
        employee.setName("Paulo Mendes");
        employee.setDocumentNumber("11144477735");
        employee.setInstitutionalEmail("paulo.mendes@usp.br");
        employee.setPosition(EmployeePosition.IT_ANALYST);
        employee.setContractType(EmployeeContractType.PERMANENT);
        employee.setDepartment(savedDepartment);
        return employee;
    }
}
