package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.mapper.TeacherMapper;
import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StaffRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Camada de serviço dos professores: CRUD, validação de unicidade e resolução das referências de chave
 * estrangeira (department).
 *
 * Por Teacher ser subtipo JOINED de Staff, a unicidade de documentNumber/institutionalEmail é validada
 * globalmente entre todo o staff via StaffRepository, não por subtipo.
 */
@Service
public class TeacherService {

    private final TeacherRepository teacherRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final StaffRepository staffRepository;
    private final TeacherMapper teacherMapper;
    private final EmployeeMapper employeeMapper;

    public TeacherService(TeacherRepository teacherRepository,
                          DepartmentRepository departmentRepository,
                          EmployeeRepository employeeRepository,
                          StaffRepository staffRepository,
                          TeacherMapper teacherMapper,
                          EmployeeMapper employeeMapper) {
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
        this.staffRepository = staffRepository;
        this.teacherMapper = teacherMapper;
        this.employeeMapper = employeeMapper;
    }

    /**
     * Lista professores de forma paginada, ordenando por {@code name} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de professores no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<TeacherResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Teacher> page = teacherRepository.findAll(pageable);

        return PageResponseDTO.from(page, teacherMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os professores de um departamento.
     *
     * @param departmentId identificador do departamento
     * @param pageable página e ordenação da requisição
     * @return a página de professores daquele departamento
     * @throws ResourceNotFoundException se não existir departamento com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<TeacherResponseDTO> findByDepartment(UUID departmentId, Pageable pageable) {
        if (!departmentRepository.existsById(departmentId)) {
            throw ResourceNotFoundException.of("Department", departmentId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Teacher> page = teacherRepository.findByDepartmentId(departmentId, pageable);

        return PageResponseDTO.from(page, teacherMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os funcionários associados a um professor.
     *
     * @param teacherId identificador do professor
     * @param pageable página e ordenação da requisição
     * @return a página de funcionários associados ao professor
     * @throws ResourceNotFoundException se não existir professor com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<EmployeeResponseDTO> findEmployeesByTeacher(UUID teacherId, Pageable pageable) {
        if (!teacherRepository.existsById(teacherId)) {
            throw ResourceNotFoundException.of("Teacher", teacherId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Employee> page = employeeRepository.findByTeachersId(teacherId, pageable);

        return PageResponseDTO.from(page, employeeMapper::toResponseDTO);
    }

    /**
     * Busca um professor pelo id.
     *
     * @param id identificador do professor
     * @return o professor encontrado, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir professor com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<TeacherResponseDTO> findById(UUID id) {
        Teacher entity = teacherRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Teacher", id));
        return new Versioned<>(teacherMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria um professor: valida a unicidade global ({@code documentNumber} e {@code institutionalEmail} entre
     * todo o staff) e resolve a referência de departamento.
     *
     * @param dto dados do professor a criar
     * @return o professor criado, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se o documentNumber ou o institutionalEmail já estiverem cadastrados
     * @throws ResourceNotFoundException se o departamento informado não existir
     */
    @Transactional
    public Versioned<TeacherResponseDTO> create(TeacherRequestDTO dto) {
        validateUniqueness(dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        Teacher entity = teacherMapper.toEntity(dto);
        entity.setDepartment(department);

        Teacher savedEntity = teacherRepository.save(entity);
        return new Versioned<>(teacherMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza um professor existente: revalida a unicidade global (exceto contra ele mesmo) e re-resolve o
     * departamento.
     *
     * @param id identificador do professor a atualizar
     * @param dto novos dados do professor
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return o professor atualizado
     * @throws ResourceNotFoundException se o professor ou o departamento informado não existir
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o professor já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se o novo documentNumber ou institutionalEmail já pertencer a outro membro do staff
     */
    @Transactional
    public TeacherResponseDTO update(UUID id, TeacherRequestDTO dto, String ifMatch) {
        Teacher entity = teacherRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Teacher", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        teacherMapper.updateEntityFromDTO(dto, entity);
        entity.setDepartment(department);

        Teacher updatedEntity = teacherRepository.save(entity);
        return teacherMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove um professor pelo id.
     *
     * Não é bloqueado por dependentes: os orientandos têm {@code teacher_id} zerado (ON DELETE SET NULL) e as
     * associações com funcionários são removidas em cascata, ambos no banco.
     *
     * @param id identificador do professor a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir professor com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o professor já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        Teacher entity = teacherRepository.findByIdWithoutRelations(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Teacher", id));

        ETagUtils.requireMatch(entity, ifMatch);

        teacherRepository.delete(entity);
    }

    /**
     * Valida unicidade dos campos antes de salvar no banco.
     * Acumula todos os erros e lança uma única ValidationException.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(TeacherRequestDTO dto) {
        new ValidationErrors()
                .addIf(staffRepository.existsByDocumentNumber(dto.getDocumentNumber()),
                        "documentNumber: Document number already registered in the system")
                .addIf(staffRepository.existsByInstitutionalEmail(dto.getInstitutionalEmail()),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByDocumentNumberAndIdNot()
     * e existsByInstitutionalEmailAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, TeacherRequestDTO dto) {
        new ValidationErrors()
                .addIf(staffRepository.existsByDocumentNumberAndIdNot(dto.getDocumentNumber(), id),
                        "documentNumber: Document number already registered in the system")
                .addIf(staffRepository.existsByInstitutionalEmailAndIdNot(dto.getInstitutionalEmail(), id),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }
}
