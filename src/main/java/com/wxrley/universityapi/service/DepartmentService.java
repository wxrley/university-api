package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.DepartmentMapper;
import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Staff;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.StaffRepository;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Camada de serviço dos departamentos: regras de negócio do CRUD, validação de unicidade (sigla e email de
 * contato) e resolução das referências de FK.
 *
 * O chefe (head) é polimórfico — resolvido como qualquer Staff (Teacher ou Employee) via StaffRepository —
 * e opcional (null quando não informado).
 */
@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UniversityRepository universityRepository;
    private final StaffRepository staffRepository;
    private final DepartmentMapper departmentMapper;

    public DepartmentService(DepartmentRepository departmentRepository,
                             UniversityRepository universityRepository,
                             StaffRepository staffRepository,
                             DepartmentMapper departmentMapper) {
        this.departmentRepository = departmentRepository;
        this.universityRepository = universityRepository;
        this.staffRepository = staffRepository;
        this.departmentMapper = departmentMapper;
    }

    /**
     * Lista departamentos de forma paginada, ordenando por {@code name} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de departamentos no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<DepartmentResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Department> page = departmentRepository.findAll(pageable);

        return PageResponseDTO.from(page, departmentMapper::toResponseDTO);
    }

    /**
     * Lista, de forma paginada, os departamentos de uma universidade.
     *
     * @param universityId identificador da universidade
     * @param pageable página e ordenação da requisição
     * @return a página de departamentos daquela universidade
     * @throws ResourceNotFoundException se não existir universidade com esse id
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<DepartmentResponseDTO> findByUniversity(UUID universityId, Pageable pageable) {
        if (!universityRepository.existsById(universityId)) {
            throw ResourceNotFoundException.of("University", universityId);
        }

        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<Department> page = departmentRepository.findByUniversityId(universityId, pageable);

        return PageResponseDTO.from(page, departmentMapper::toResponseDTO);
    }

    /**
     * Busca um departamento pelo id.
     *
     * @param id identificador do departamento
     * @return o departamento encontrado, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir departamento com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<DepartmentResponseDTO> findById(UUID id) {
        Department entity = departmentRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Department", id));
        return new Versioned<>(departmentMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria um departamento: valida a unicidade (sigla e email de contato) e resolve as referências de
     * universidade e de chefe ({@code head}, opcional).
     *
     * @param dto dados do departamento a criar
     * @return o departamento criado, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se a sigla ou o email de contato já estiverem cadastrados
     * @throws ResourceNotFoundException se a universidade informada, ou o chefe (quando informado), não existir
     */
    @Transactional
    public Versioned<DepartmentResponseDTO> create(DepartmentRequestDTO dto) {
        validateUniqueness(dto);

        University university = universityRepository.findById(dto.getUniversityId())
                .orElseThrow(() -> ResourceNotFoundException.of("University", dto.getUniversityId()));

        Staff head = resolveHead(dto.getHeadId());

        Department entity = departmentMapper.toEntity(dto);
        entity.setUniversity(university);
        entity.setHead(head);

        Department savedEntity = departmentRepository.save(entity);
        return new Versioned<>(departmentMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza um departamento existente: revalida a unicidade (exceto contra ele mesmo) e re-resolve a
     * universidade e o chefe.
     *
     * @param id identificador do departamento a atualizar
     * @param dto novos dados do departamento
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return o departamento atualizado
     * @throws ResourceNotFoundException se o departamento, a universidade, ou o chefe informado não existir
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o departamento já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se a nova sigla ou email de contato já pertencer a outro departamento
     */
    @Transactional
    public DepartmentResponseDTO update(UUID id, DepartmentRequestDTO dto, String ifMatch) {
        Department entity = departmentRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Department", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        University university = universityRepository.findById(dto.getUniversityId())
                .orElseThrow(() -> ResourceNotFoundException.of("University", dto.getUniversityId()));

        Staff head = resolveHead(dto.getHeadId());

        departmentMapper.updateEntityFromDTO(dto, entity);
        entity.setUniversity(university);
        entity.setHead(head);

        Department updatedEntity = departmentRepository.save(entity);
        return departmentMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove um departamento pelo id.
     *
     * Se houver professores, funcionários ou alunos vinculados, a FK do banco rejeita a remoção
     * (convertida em 409 no {@code GlobalExceptionHandler}).
     *
     * @param id identificador do departamento a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir departamento com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o departamento já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        Department entity = departmentRepository.findByIdWithoutRelations(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Department", id));

        ETagUtils.requireMatch(entity, ifMatch);

        departmentRepository.delete(entity);
    }

    /**
     * Resolve o chefe a partir do id informado, aceitando qualquer Staff (Teacher ou Employee).
     * Retorna null quando headId é null (departamento sem chefe).
     *
     * @param headId id do chefe no quadro de pessoal, ou null
     * @return o Staff correspondente, ou null se headId for null
     * @throws ResourceNotFoundException se headId não for null e não houver Staff com esse id
     */
    private Staff resolveHead(UUID headId) {
        if (headId == null) {
            return null;
        }
        return staffRepository.findById(headId)
                .orElseThrow(() -> ResourceNotFoundException.of("Head", headId));
    }

    /**
     * Valida unicidade da sigla e do email de contato (este só se informado) antes de salvar (create).
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(DepartmentRequestDTO dto) {
        new ValidationErrors()
                .addIf(departmentRepository.existsByAcronym(dto.getAcronym()),
                        "acronym: Acronym already registered in the system")
                .addIf(dto.getContactEmail() != null
                                && departmentRepository.existsByContactEmail(dto.getContactEmail()),
                        "contactEmail: Contact email already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByAcronymAndIdNot() e
     * existsByContactEmailAndIdNot(). contactEmail é opcional — só valida se informado.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, DepartmentRequestDTO dto) {
        new ValidationErrors()
                .addIf(departmentRepository.existsByAcronymAndIdNot(dto.getAcronym(), id),
                        "acronym: Acronym already registered in the system")
                .addIf(dto.getContactEmail() != null
                                && departmentRepository.existsByContactEmailAndIdNot(dto.getContactEmail(), id),
                        "contactEmail: Contact email already registered in the system")
                .throwIfAny();
    }
}
