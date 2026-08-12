package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Prova o locking otimista do {@code @Version} (BaseEntity) sobre uma entidade plana (University):
 * a versão nasce em 0, incrementa a cada update, e tanto um update quanto um delete sobre uma versão
 * defasada (simulando duas requisições concorrentes) falham com
 * {@code ObjectOptimisticLockingFailureException} — o lost update e a remoção por cima de alteração alheia
 * são barrados em vez de acontecerem em silêncio.
 *
 * Um último caso repete a prova sobre {@code Teacher}, subtipo JOINED, onde a coluna {@code version} fica na
 * tabela raiz {@code staff} e os atributos alterados ficam em {@code teacher} — a configuração em que o
 * mecanismo poderia divergir da entidade plana.
 *
 * Slice JPA em H2: o mecanismo é do próprio Hibernate ({@code UPDATE ... WHERE version = ?} + checagem
 * de linhas afetadas), reproduzido fielmente sem precisar do PostgreSQL real (ao contrário de coisas
 * como {@code ON DELETE SET NULL}, que vivem nos {@code *IT}).
 */
@DataJpaTestWithAuditing
class OptimisticLockingTest {

    @Autowired
    private UniversityRepository universityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void version_ShouldStartAtZero_OnFirstPersist() {
        University saved = universityRepository.saveAndFlush(newUniversity("USP"));

        assertEquals(Long.valueOf(0L), saved.getVersion());
    }

    @Test
    void version_ShouldBeSeeded_BeforeTheFlush() {
        // save() sozinho é persist(): sem flush, nada foi ao banco ainda. Os services criam assim, e o
        // controller lê getVersion() da entidade devolvida para montar o ETag do 201 — se o Hibernate só
        // atribuísse a versão no flush, o ETag do create sairia de um null.
        University saved = universityRepository.save(newUniversity("USP"));

        assertEquals(Long.valueOf(0L), saved.getVersion());
    }

    @Test
    void version_ShouldIncrement_OnEachUpdate() {
        University saved = universityRepository.saveAndFlush(newUniversity("USP"));
        entityManager.clear();

        University loaded = universityRepository.findById(saved.getId()).orElseThrow();
        loaded.setName("University of Sao Paulo");
        University updated = universityRepository.saveAndFlush(loaded);

        assertEquals(Long.valueOf(1L), updated.getVersion());
    }

    @Test
    void concurrentUpdate_ShouldRejectStaleWrite_WithOptimisticLockFailure() {
        // Estado inicial: version 0.
        University saved = universityRepository.saveAndFlush(newUniversity("USP"));
        UUID id = saved.getId();
        entityManager.clear();

        // "Request A": carrega (version 0), altera e grava -> version 1 no banco.
        University requestA = universityRepository.findById(id).orElseThrow();
        requestA.setName("University of Sao Paulo - Update A");
        universityRepository.saveAndFlush(requestA);
        entityManager.clear();

        // "Request B": traz um snapshot defasado (version 0) e tenta gravar por cima.
        University requestB = newUniversity("USP");
        ReflectionTestUtils.setField(requestB, "id", id);
        ReflectionTestUtils.setField(requestB, "version", 0L);
        requestB.setName("University of Sao Paulo - Update B");

        // O UPDATE de B vira WHERE id = ? AND version = 0; a linha já está em 1 -> 0 linhas -> falha.
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> universityRepository.saveAndFlush(requestB));
    }

    @Test
    void staleDelete_ShouldRejectRemoval_WithOptimisticLockFailure() {
        // Estado inicial: version 0.
        University saved = universityRepository.saveAndFlush(newUniversity("USP"));
        UUID id = saved.getId();
        entityManager.clear();

        // Carrega no contexto de persistência com a versão corrente (0).
        University loaded = universityRepository.findById(id).orElseThrow();

        // Simula o commit de outra requisição sobre a mesma linha, por fora do contexto: a versão no banco
        // vai a 1 enquanto o snapshot em memória continua em 0. Um UPDATE pela entidade não serviria — ele
        // atualizaria o snapshot junto, que é justamente o que precisa ficar defasado.
        entityManager.getEntityManager()
                .createNativeQuery("update university set version = 1 where id = :id")
                .setParameter("id", id)
                .executeUpdate();

        // O DELETE vira WHERE id = ? AND version = 0; a linha já está em 1 -> 0 linhas -> falha, em vez de
        // apagar por cima da alteração alheia. O flush vai pelo repositório para o Spring traduzir a exceção.
        universityRepository.delete(loaded);

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> universityRepository.flush());
    }

    @Test
    void concurrentUpdateOfJoinedSubtype_ShouldRejectStaleWrite_WithOptimisticLockFailure() {
        // Estado inicial: version 0, na tabela staff.
        UUID departmentId = persistDepartment().getId();
        Teacher saved = teacherRepository.saveAndFlush(newTeacher(departmentRepository.findById(departmentId).orElseThrow()));
        UUID id = saved.getId();
        entityManager.clear();

        // "Request A": altera SÓ um campo da tabela teacher (a titulação) e grava.
        Teacher requestA = teacherRepository.findById(id).orElseThrow();
        requestA.setAcademicDegree(TeacherAcademicDegree.POSTDOCTORATE);
        Teacher updatedA = teacherRepository.saveAndFlush(requestA);

        // O ponto do caso: nada mudou em staff, mas a versão que mora lá tem que avançar mesmo assim —
        // senão o lock não cobriria alteração de subtipo.
        assertEquals(Long.valueOf(1L), updatedA.getVersion());
        entityManager.clear();

        // "Request B": snapshot defasado (version 0) tentando gravar por cima.
        Teacher requestB = newTeacher(departmentRepository.findById(departmentId).orElseThrow());
        ReflectionTestUtils.setField(requestB, "id", id);
        ReflectionTestUtils.setField(requestB, "version", 0L);
        requestB.setAcademicDegree(TeacherAcademicDegree.MASTER);

        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> teacherRepository.saveAndFlush(requestB));
    }

    private Department persistDepartment() {
        University university = universityRepository.saveAndFlush(newUniversity("UNI"));

        Department department = new Department();
        department.setName("Department of Computer Science");
        department.setAcronym("DCS");
        department.setUniversity(university);
        return departmentRepository.saveAndFlush(department);
    }

    private Teacher newTeacher(Department department) {
        Teacher teacher = new Teacher();
        teacher.setName("Roberto Oliveira");
        teacher.setDocumentNumber("11122233344");
        teacher.setInstitutionalEmail("roberto@usp.br");
        teacher.setAcademicDegree(TeacherAcademicDegree.DOCTORATE);
        teacher.setWorkSchedule(TeacherWorkSchedule.EXCLUSIVE_DEDICATION);
        teacher.setDepartment(department);
        return teacher;
    }

    private University newUniversity(String acronym) {
        University university = new University();
        university.setName("University " + acronym);
        university.setAcronym(acronym);
        university.setUniversityType(UniversityType.PUBLIC);
        return university;
    }
}
