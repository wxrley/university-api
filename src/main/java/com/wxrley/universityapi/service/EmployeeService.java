package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StaffRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Camada de serviço dos funcionários: CRUD e resolução do department (FK). Valida a unicidade de
 * documentNumber/institutionalEmail globalmente entre todo o staff via StaffRepository (não por subtipo),
 * pois essas colunas vivem na tabela staff.
 *
 * As associações M2M employee↔teacher e employee↔student (e suas leituras) vivem no
 * EmployeeAssociationService, mantendo este serviço focado no ciclo de vida do próprio funcionário.
 */
@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final StaffRepository staffRepository;
    private final EmployeeMapper employeeMapper;

    public EmployeeService(EmployeeRepository employeeRepository,
                           DepartmentRepository departmentRepository,
                           StaffRepository staffRepository,
                           EmployeeMapper employeeMapper) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.staffRepository = staffRepository;
        this.employeeMapper = employeeMapper;
    }

    /**
     * Lista funcionários de forma paginada, ordenando por {@code name} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de funcionários no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<EmployeeResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Employee> page = employeeRepository.findAll(pageable);

        return PageResponseDTO.from(page, employeeMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os funcionários de um departamento.
     *
     * @param departmentId identificador do departamento
     * @param pageable página e ordenação da requisição
     * @return a página de funcionários daquele departamento
     * @throws ResourceNotFoundException se não existir departamento com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<EmployeeResponseDTO> findByDepartment(UUID departmentId, Pageable pageable) {
        if (!departmentRepository.existsById(departmentId)) {
            throw ResourceNotFoundException.of("Department", departmentId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Employee> page = employeeRepository.findByDepartmentId(departmentId, pageable);

        return PageResponseDTO.from(page, employeeMapper::toResponseDTO);
    }

    /**
     * Busca um funcionário pelo id.
     *
     * @param id identificador do funcionário
     * @return o funcionário encontrado, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir funcionário com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<EmployeeResponseDTO> findById(UUID id) {
        Employee entity = employeeRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Employee", id));
        return new Versioned<>(employeeMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria um funcionário: valida a unicidade global ({@code documentNumber} e {@code institutionalEmail}
     * entre todo o staff) e resolve a referência de departamento.
     *
     * @param dto dados do funcionário a criar
     * @return o funcionário criado, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se o documentNumber ou o institutionalEmail já estiverem cadastrados
     * @throws ResourceNotFoundException se o departamento informado não existir
     */
    @Transactional
    public Versioned<EmployeeResponseDTO> create(EmployeeRequestDTO dto) {
        validateUniqueness(dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        Employee entity = employeeMapper.toEntity(dto);
        entity.setDepartment(department);

        Employee savedEntity = employeeRepository.save(entity);
        return new Versioned<>(employeeMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza um funcionário existente: revalida a unicidade global (exceto contra ele mesmo) e re-resolve o
     * departamento.
     *
     * @param id identificador do funcionário a atualizar
     * @param dto novos dados do funcionário
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return o funcionário atualizado
     * @throws ResourceNotFoundException se o funcionário ou o departamento informado não existir
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o funcionário já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se o novo documentNumber ou institutionalEmail já pertencer a outro membro do staff
     */
    @Transactional
    public EmployeeResponseDTO update(UUID id, EmployeeRequestDTO dto, String ifMatch) {
        Employee entity = employeeRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Employee", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Department", dto.getDepartmentId()));

        employeeMapper.updateEntityFromDTO(dto, entity);
        entity.setDepartment(department);

        Employee updatedEntity = employeeRepository.save(entity);
        return employeeMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove um funcionário pelo id.
     *
     * Não é bloqueado por dependentes: as associações M2M (com professores e alunos) são removidas em
     * cascata e, se o funcionário for chefe de algum departamento, o {@code head_id} é zerado — tudo no banco.
     *
     * @param id identificador do funcionário a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir funcionário com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o funcionário já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        Employee entity = employeeRepository.findByIdWithoutRelations(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Employee", id));

        ETagUtils.requireMatch(entity, ifMatch);

        // As linhas M2M (teacher_employee, student_employee) que apontam para este employee são
        // removidas pelo ON DELETE CASCADE das FKs, gerado pelo @OnDelete das link entities
        // TeacherEmployee/StudentEmployee — a limpeza acontece no banco.
        employeeRepository.delete(entity);
    }

    /**
     * Valida unicidade dos campos antes de salvar no banco. Acumula todos os erros e lança uma única
     * ValidationException.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(EmployeeRequestDTO dto) {
        new ValidationErrors()
                .addIf(staffRepository.existsByDocumentNumber(dto.getDocumentNumber()),
                        "documentNumber: Document number already registered in the system")
                .addIf(staffRepository.existsByInstitutionalEmail(dto.getInstitutionalEmail()),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByDocumentNumberAndIdNot() e
     * existsByInstitutionalEmailAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, EmployeeRequestDTO dto) {
        new ValidationErrors()
                .addIf(staffRepository.existsByDocumentNumberAndIdNot(dto.getDocumentNumber(), id),
                        "documentNumber: Document number already registered in the system")
                .addIf(staffRepository.existsByInstitutionalEmailAndIdNot(dto.getInstitutionalEmail(), id),
                        "institutionalEmail: Institutional email already registered in the system")
                .throwIfAny();
    }
}
