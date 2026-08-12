package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Prova que a exclusão atravessa até o banco quando o chefe pertence ao departamento que chefia — o arranjo
 * em que {@code Department.head} e {@code Staff.department} apontam um para o outro.
 *
 * É o ciclo que torna a exclusão sensível ao que a busca carrega: com as duas pontas gerenciadas no mesmo
 * contexto de persistência, o Hibernate encontra uma referência para a entidade em remoção e aborta o flush
 * antes do DELETE. Por isso os três services buscam por {@code findByIdWithoutRelations} no delete, e é isso
 * que estes casos prendem — excluir o chefe zera a chefia, e excluir o departamento chega à FK.
 *
 * Contexto completo em vez de Mockito porque o que se exercita não é a lógica do service, coberta nos
 * {@code *ServiceTest} com repositórios mockados, e sim o comportamento do contexto de persistência, que só
 * um EntityManager real reproduz. H2 basta: a checagem é do próprio Hibernate e o {@code @OnDelete} chega ao
 * DDL gerado aqui como chega ao PostgreSQL. A verificação do {@code head_id} contra o banco real, pelo lado
 * do repositório, fica no {@code DatabaseBehaviorIT}.
 */
@SpringBootTest
@ActiveProfiles("test")
class HeadDeletionTest {

    // Sufixo por registro criado: o contexto é compartilhado entre os testes da classe e os campos únicos
    // (sigla, email institucional) não podem colidir entre um caso e outro.
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private UniversityService universityService;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private TeacherService teacherService;

    @Autowired
    private EmployeeService employeeService;

    @Test
    void deleteTeacher_ShouldClearTheHead_WhenTheTeacherHeadsItsOwnDepartment() {
        UUID universityId = newUniversity();
        UUID departmentId = newDepartment(universityId);
        UUID teacherId = newTeacher(departmentId, "52998224725");
        assignHead(departmentId, universityId, teacherId);

        teacherService.delete(teacherId, teacherService.findById(teacherId).etag());

        assertNull(departmentService.findById(departmentId).body().getHeadId());
    }

    @Test
    void deleteEmployee_ShouldClearTheHead_WhenTheEmployeeHeadsItsOwnDepartment() {
        UUID universityId = newUniversity();
        UUID departmentId = newDepartment(universityId);
        UUID employeeId = newEmployee(departmentId, "11144477735");
        assignHead(departmentId, universityId, employeeId);

        employeeService.delete(employeeId, employeeService.findById(employeeId).etag());

        assertNull(departmentService.findById(departmentId).body().getHeadId());
    }

    @Test
    void deleteDepartment_ShouldReachTheForeignKey_WhenItsHeadIsOneOfItsOwnStaff() {
        UUID universityId = newUniversity();
        UUID departmentId = newDepartment(universityId);
        assignHead(departmentId, universityId, newTeacher(departmentId, "15350946056"));

        // O professor continua vinculado ao departamento, então a FK recusa a remoção e o
        // DataIntegrityViolationException é o 409 de dependentes do contrato. A asserção é sobre chegar ao
        // banco: uma falha no flush levantaria InvalidDataAccessApiUsageException antes do DELETE.
        assertThrows(DataIntegrityViolationException.class,
                () -> departmentService.delete(departmentId, currentEtagOfDepartment(departmentId)));
    }

    private UUID newUniversity() {
        UniversityRequestDTO dto = new UniversityRequestDTO();
        dto.setName("University " + next());
        dto.setAcronym(next());
        dto.setUniversityType("PUBLIC");

        return universityService.create(dto).body().getId();
    }

    private UUID newDepartment(UUID universityId) {
        DepartmentRequestDTO dto = new DepartmentRequestDTO();
        dto.setName("Department " + next());
        dto.setAcronym(next());
        dto.setUniversityId(universityId);

        return departmentService.create(dto).body().getId();
    }

    private UUID newTeacher(UUID departmentId, String documentNumber) {
        TeacherRequestDTO dto = new TeacherRequestDTO();
        dto.setName("Teacher " + next());
        dto.setDocumentNumber(documentNumber);
        dto.setInstitutionalEmail("teacher" + next() + "@university.edu");
        dto.setAcademicDegree("DOCTORATE");
        dto.setWorkSchedule("FORTY_HOURS");
        dto.setDepartmentId(departmentId);

        return teacherService.create(dto).body().getId();
    }

    private UUID newEmployee(UUID departmentId, String documentNumber) {
        EmployeeRequestDTO dto = new EmployeeRequestDTO();
        dto.setName("Employee " + next());
        dto.setDocumentNumber(documentNumber);
        dto.setInstitutionalEmail("employee" + next() + "@university.edu");
        dto.setPosition("ADMINISTRATIVE_MANAGER");
        dto.setContractType("PERMANENT");
        dto.setDepartmentId(departmentId);

        return employeeService.create(dto).body().getId();
    }

    // O head só entra por update: o departamento precisa existir antes do staff que o chefia.
    private void assignHead(UUID departmentId, UUID universityId, UUID headId) {
        Versioned<DepartmentResponseDTO> current = departmentService.findById(departmentId);

        DepartmentRequestDTO dto = new DepartmentRequestDTO();
        dto.setName(current.body().getName());
        dto.setAcronym(current.body().getAcronym());
        dto.setHeadId(headId);
        dto.setUniversityId(universityId);

        departmentService.update(departmentId, dto, current.etag());
    }

    private String currentEtagOfDepartment(UUID departmentId) {
        return departmentService.findById(departmentId).etag();
    }

    private String next() {
        return "HD" + SEQUENCE.incrementAndGet();
    }
}
