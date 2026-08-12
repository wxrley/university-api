package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.mapper.StudentMapper;
import com.wxrley.universityapi.dto.request.StudentRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StudentRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Camada de serviço dos alunos: CRUD, validação de unicidade (documentNumber, registrationNumber,
 * institutionalEmail) e resolução das referências de FK — department obrigatório e teacher
 * orientador opcional.
 *
 * O orientador é resolvido por {@link #resolveTeacher} e aceita ausência de vínculo: um teacherId nulo
 * deixa o aluno sem orientador.
 */
@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final DepartmentRepository departmentRepository;
    private final TeacherRepository teacherRepository;
    private final EmployeeRepository employeeRepository;
    private final StudentMapper studentMapper;
    private final EmployeeMapper employeeMapper;

    public StudentService(StudentRepository studentRepository,
                          DepartmentRepository departmentRepository,
                          TeacherRepository teacherRepository,
                          EmployeeRepository employeeRepository,
                          StudentMapper studentMapper,
                          EmployeeMapper employeeMapper) {
        this.studentRepository = studentRepository;
        this.departmentRepository = departmentRepository;
        this.teacherRepository = teacherRepository;
        this.employeeRepository = employeeRepository;
        this.studentMapper = studentMapper;
        this.employeeMapper = employeeMapper;
    }

    /**
     * Lista alunos de forma paginada, ordenando por {@code name} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de alunos no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<StudentResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Student> page = studentRepository.findAll(pageable);

        return PageResponseDTO.from(page, studentMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os alunos de um departamento.
     *
     * @param departmentId identificador do departamento
     * @param pageable página e ordenação da requisição
     * @return a página de alunos daquele departamento
     * @throws ResourceNotFoundException se não existir departamento com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<StudentResponseDTO> findByDepartment(UUID departmentId, Pageable pageable) {
        if (!departmentRepository.existsById(departmentId)) {
            throw ResourceNotFoundException.of("Department", departmentId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Student> page = studentRepository.findByDepartmentId(departmentId, pageable);

        return PageResponseDTO.from(page, studentMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os alunos orientados por um professor.
     *
     * @param teacherId identificador do professor orientador
     * @param pageable página e ordenação da requisição
     * @return a página de alunos orientados por aquele professor
     * @throws ResourceNotFoundException se não existir professor com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<StudentResponseDTO> findByTeacher(UUID teacherId, Pageable pageable) {
        if (!teacherRepository.existsById(teacherId)) {
            throw ResourceNotFoundException.of("Teacher", teacherId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Student> page = studentRepository.findByTeacherId(teacherId, pageable);

        return PageResponseDTO.from(page, studentMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os funcionários associados a um aluno.
     *
     * @param studentId identificador do aluno
     * @param pageable página e ordenação da requisição
     * @return a página de funcionários associados ao aluno
     * @throws ResourceNotFoundException se não existir aluno com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<EmployeeResponseDTO> findEmployeesByStudent(UUID studentId, Pageable pageable) {
        if (!studentRepository.existsById(studentId)) {
            throw ResourceNotFoundException.of("Student", studentId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Employee> page = employeeRepository.findByStudentsId(studentId, pageable);

        return PageResponseDTO.from(page, employeeMapper::toResponseDTO);
    }

    /**
     * Busca um aluno pelo id.
     *
     * @param id identificador do aluno
     * @return o aluno encontrado, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir aluno com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<StudentResponseDTO> findById(UUID id) {
        Student entity = studentRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student", id));
        return new Versioned<>(studentMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria um aluno: valida a unicidade ({@code documentNumber}, {@code registrationNumber} e
     * {@code institutionalEmail}), resolve o departamento (obrigatório) e o orientador (opcional).
     *
     * @param dto dados do aluno a criar
     * @return o aluno criado, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se documentNumber, registrationNumber ou institutionalEmail já estiverem cadastrados
     * @throws ResourceNotFoundException se o departamento, ou o orientador (quando informado), não existir
     */
    @Transactional
    public Versioned<StudentResponseDTO> create(StudentRequestDTO dto) {
        validateUniqueness(dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        Teacher teacher = resolveTeacher(dto.getTeacherId());

        Student entity = studentMapper.toEntity(dto);
        entity.setDepartment(department);
        entity.setTeacher(teacher);

        Student savedEntity = studentRepository.save(entity);
        return new Versioned<>(studentMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza um aluno existente: revalida a unicidade (exceto contra ele mesmo) e re-resolve o departamento
     * e o orientador.
     *
     * @param id identificador do aluno a atualizar
     * @param dto novos dados do aluno
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return o aluno atualizado
     * @throws ResourceNotFoundException se o aluno, o departamento, ou o orientador informado não existir
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o aluno já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se o novo documentNumber, registrationNumber ou institutionalEmail já pertencer a outro aluno
     */
    @Transactional
    public StudentResponseDTO update(UUID id, StudentRequestDTO dto, String ifMatch) {
        Student entity = studentRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        Teacher teacher = resolveTeacher(dto.getTeacherId());

        studentMapper.updateEntityFromDTO(dto, entity);
        entity.setDepartment(department);
        entity.setTeacher(teacher);

        Student updatedEntity = studentRepository.save(entity);
        return studentMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove um aluno pelo id.
     *
     * Não é bloqueado por dependentes: a carteira ({@code StudentCard}) e as associações com funcionários
     * são removidas em cascata no banco.
     *
     * @param id identificador do aluno a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir aluno com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o aluno já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        Student entity = studentRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student", id));

        ETagUtils.requireMatch(entity, ifMatch);

        studentRepository.delete(entity);
    }

    /**
     * Resolve o orientador a partir do id informado, aceitando vínculo opcional. Retorna null quando
     * teacherId é null (aluno sem orientador).
     *
     * @param teacherId id do professor orientador, ou null
     * @return o Teacher correspondente, ou null se teacherId for null
     * @throws ResourceNotFoundException se teacherId não for null e não houver Teacher com esse id
     */
    private Teacher resolveTeacher(UUID teacherId) {
        if (teacherId == null) {
            return null;
        }
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> ResourceNotFoundException.of("Teacher", teacherId));
    }

    /**
     * Valida unicidade dos campos antes de salvar no banco.
     * Acumula todos os erros e lança uma única ValidationException.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(StudentRequestDTO dto) {
        new ValidationErrors()
                .addIf(studentRepository.existsByDocumentNumber(dto.getDocumentNumber()),
                        "documentNumber: Document number already registered in the system")
                .addIf(studentRepository.existsByRegistrationNumber(dto.getRegistrationNumber()),
                        "registrationNumber: Registration number already registered in the system")
                .addIf(studentRepository.existsByInstitutionalEmail(dto.getInstitutionalEmail()),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByDocumentNumberAndIdNot(),
     * existsByRegistrationNumberAndIdNot() e existsByInstitutionalEmailAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, StudentRequestDTO dto) {
        new ValidationErrors()
                .addIf(studentRepository.existsByDocumentNumberAndIdNot(dto.getDocumentNumber(), id),
                        "documentNumber: Document number already registered in the system")
                .addIf(studentRepository.existsByRegistrationNumberAndIdNot(dto.getRegistrationNumber(), id),
                        "registrationNumber: Registration number already registered in the system")
                .addIf(studentRepository.existsByInstitutionalEmailAndIdNot(dto.getInstitutionalEmail(), id),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }
}
