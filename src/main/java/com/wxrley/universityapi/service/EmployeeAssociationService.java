package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.StudentMapper;
import com.wxrley.universityapi.dto.mapper.TeacherMapper;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.exception.ConflictException;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StudentRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Dono das associações M2M employee↔teacher e employee↔student: as leituras "quem está associado a este
 * funcionário" e as operações associate/disassociate. Usa queries nativas sobre as link entities
 * (TeacherEmployee/StudentEmployee) e aplica o contrato 409 (par já associado) / 404 (par inexistente).
 *
 * Extraído do EmployeeService para isolar a responsabilidade de associação do CRUD do funcionário.
 */
@Service
public class EmployeeAssociationService {

    private final EmployeeRepository employeeRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final TeacherMapper teacherMapper;
    private final StudentMapper studentMapper;

    public EmployeeAssociationService(EmployeeRepository employeeRepository,
                                      TeacherRepository teacherRepository,
                                      StudentRepository studentRepository,
                                      TeacherMapper teacherMapper,
                                      StudentMapper studentMapper) {
        this.employeeRepository = employeeRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.teacherMapper = teacherMapper;
        this.studentMapper = studentMapper;
    }

    /**
     * Lista, de forma paginada, os professores associados a um funcionário.
     *
     * @param employeeId identificador do funcionário
     * @param pageable página e ordenação da requisição
     * @return a página de professores associados ao funcionário
     * @throws ResourceNotFoundException se não existir funcionário com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<TeacherResponseDTO> findTeachersByEmployee(UUID employeeId, Pageable pageable) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Teacher> page = teacherRepository.findByEmployeesId(employeeId, pageable);

        return PageResponseDTO.from(page, teacherMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os alunos associados a um funcionário.
     *
     * @param employeeId identificador do funcionário
     * @param pageable página e ordenação da requisição
     * @return a página de alunos associados ao funcionário
     * @throws ResourceNotFoundException se não existir funcionário com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<StudentResponseDTO> findStudentsByEmployee(UUID employeeId, Pageable pageable) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Student> page = studentRepository.findByEmployeesId(employeeId, pageable);

        return PageResponseDTO.from(page, studentMapper::toResponseDTO);
    }

    /**
     * Associa um professor a um funcionário (link na tabela {@code teacher_employee}).
     *
     * @param employeeId identificador do funcionário
     * @param teacherId identificador do professor
     * @throws ResourceNotFoundException se o funcionário ou o professor não existir
     * @throws ConflictException se o par já estiver associado
     */
    @Transactional
    public void associateTeacher(UUID employeeId, UUID teacherId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }
        if (!teacherRepository.existsById(teacherId)) {
            throw ResourceNotFoundException.of("Teacher", teacherId);
        }

        // Par já associado é conflito com o estado atual (não erro de input) -> 409, coerente com o
        // backstop concorrente da PK composta (23505 -> 409): o resultado é o mesmo com ou sem race condition.
        if (teacherRepository.existsEmployeeAssociation(teacherId, employeeId)) {
            throw new ConflictException(
                    "Employee " + employeeId + " is already associated with teacher " + teacherId);
        }
        teacherRepository.addEmployee(teacherId, employeeId);
    }

    /**
     * Desassocia um professor de um funcionário (remove o link em {@code teacher_employee}).
     *
     * @param employeeId identificador do funcionário
     * @param teacherId identificador do professor
     * @throws ResourceNotFoundException se o funcionário, o professor, ou a associação entre eles não existir
     */
    @Transactional
    public void disassociateTeacher(UUID employeeId, UUID teacherId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }
        if (!teacherRepository.existsById(teacherId)) {
            throw ResourceNotFoundException.of("Teacher", teacherId);
        }

        // Desassociar um par inexistente é remover um recurso de associação que não existe -> 404,
        // mesmo idioma do recurso ausente tratado acima.
        if (!teacherRepository.existsEmployeeAssociation(teacherId, employeeId)) {
            throw new ResourceNotFoundException(
                    "Association between employee " + employeeId + " and teacher " + teacherId + " not found");
        }
        teacherRepository.removeEmployee(teacherId, employeeId);
    }

    /**
     * Associa um aluno a um funcionário (link na tabela {@code student_employee}).
     *
     * @param employeeId identificador do funcionário
     * @param studentId identificador do aluno
     * @throws ResourceNotFoundException se o funcionário ou o aluno não existir
     * @throws ConflictException se o par já estiver associado
     */
    @Transactional
    public void associateStudent(UUID employeeId, UUID studentId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }
        if (!studentRepository.existsById(studentId)) {
            throw ResourceNotFoundException.of("Student", studentId);
        }

        // Par já associado: conflito de estado -> 409 (mesma semântica de associateTeacher).
        if (studentRepository.existsEmployeeAssociation(studentId, employeeId)) {
            throw new ConflictException(
                    "Employee " + employeeId + " is already associated with student " + studentId);
        }
        studentRepository.addEmployee(studentId, employeeId);
    }

    /**
     * Desassocia um aluno de um funcionário (remove o link em {@code student_employee}).
     *
     * @param employeeId identificador do funcionário
     * @param studentId identificador do aluno
     * @throws ResourceNotFoundException se o funcionário, o aluno, ou a associação entre eles não existir
     */
    @Transactional
    public void disassociateStudent(UUID employeeId, UUID studentId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw ResourceNotFoundException.of("Employee", employeeId);
        }
        if (!studentRepository.existsById(studentId)) {
            throw ResourceNotFoundException.of("Student", studentId);
        }

        // Associação inexistente -> 404 (mesma semântica de disassociateTeacher).
        if (!studentRepository.existsEmployeeAssociation(studentId, employeeId)) {
            throw new ResourceNotFoundException(
                    "Association between employee " + employeeId + " and student " + studentId + " not found");
        }
        studentRepository.removeEmployee(studentId, employeeId);
    }
}
