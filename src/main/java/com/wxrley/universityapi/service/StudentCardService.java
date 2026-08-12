package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.StudentCardMapper;
import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentCardResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.StudentCard;
import com.wxrley.universityapi.repository.StudentCardRepository;
import com.wxrley.universityapi.repository.StudentRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Camada de serviço das carteiras de estudante: CRUD e validação de unicidade.
 *
 * Garante o número de carteira único e o vínculo 1:1 com o aluno (cada aluno tem no máximo uma carteira,
 * via existsByStudentId). A FK do aluno é resolvida por findById; a ordem das datas (validade posterior à
 * emissão) é validada pela constraint @ExpiryAfterIssueDate no StudentCardRequestDTO; a plausibilidade da
 * data de emissão contra a idade do aluno, por validateIssueDateAfterMinimumAge.
 */
@Service
public class StudentCardService {

    // Mesmo conceito de idade mínima plausível de aluno que o default de ReasonableBirthDate.min() —
    // duplicado aqui (e não importado de lá) para não acoplar o service a uma classe de validation.
    private static final int MIN_ENROLLMENT_AGE = 10;

    private final StudentCardRepository studentCardRepository;
    private final StudentRepository studentRepository;
    private final StudentCardMapper studentCardMapper;

    public StudentCardService(StudentCardRepository studentCardRepository,
                              StudentRepository studentRepository,
                              StudentCardMapper studentCardMapper) {
        this.studentCardRepository = studentCardRepository;
        this.studentRepository = studentRepository;
        this.studentCardMapper = studentCardMapper;
    }

    /**
     * Lista carteiras de estudante de forma paginada, ordenando por {@code cardNumber} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de carteiras no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<StudentCardResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "cardNumber");
        Page<StudentCard> page = studentCardRepository.findAll(pageable);

        return PageResponseDTO.from(page, studentCardMapper::toResponseDTO);
    }

    /**
     * Busca uma carteira de estudante pelo id.
     *
     * @param id identificador da carteira
     * @return a carteira encontrada, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir carteira com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<StudentCardResponseDTO> findById(UUID id) {
        StudentCard entity = studentCardRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student card", id));
        return new Versioned<>(studentCardMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Busca a carteira de um aluno pelo id do aluno (vínculo 1:1).
     *
     * @param studentId identificador do aluno
     * @return a carteira daquele aluno, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se o aluno não existir, ou se existir mas não tiver carteira
     */
    @Transactional(readOnly = true)
    public Versioned<StudentCardResponseDTO> findByStudent(UUID studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw ResourceNotFoundException.of("Student", studentId);
        }

        StudentCard entity = studentCardRepository.findByStudentId(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student card with student id " + studentId + " not found"));
        return new Versioned<>(studentCardMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria uma carteira de estudante: valida a unicidade ({@code cardNumber} e o vínculo 1:1 com o aluno),
     * resolve a referência ao aluno e valida a data de emissão contra a idade mínima do aluno.
     *
     * @param dto dados da carteira a criar
     * @return a carteira criada, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se o cardNumber já existir, o aluno já
     *         tiver uma carteira, ou issueDate for anterior ao aluno completar a idade mínima
     * @throws ResourceNotFoundException se o aluno informado não existir
     */
    @Transactional
    public Versioned<StudentCardResponseDTO> create(StudentCardRequestDTO dto) {
        validateUniqueness(dto);

        Student student = studentRepository.findById(dto.getStudentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Student", dto.getStudentId()));

        validateIssueDateAfterMinimumAge(dto.getIssueDate(), student);

        StudentCard entity = studentCardMapper.toEntity(dto);
        entity.setStudent(student);

        StudentCard savedEntity = studentCardRepository.save(entity);
        return new Versioned<>(studentCardMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza uma carteira de estudante existente: revalida a unicidade (exceto contra ela mesma),
     * re-resolve o aluno e revalida a data de emissão contra a idade mínima do aluno.
     *
     * @param id identificador da carteira a atualizar
     * @param dto novos dados da carteira
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return a carteira atualizada
     * @throws ResourceNotFoundException se a carteira ou o aluno informado não existir
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se a carteira já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se o novo cardNumber já existir, o
     *         aluno já tiver outra carteira, ou issueDate for anterior ao aluno completar a idade mínima
     */
    @Transactional
    public StudentCardResponseDTO update(UUID id, StudentCardRequestDTO dto, String ifMatch) {
        StudentCard entity = studentCardRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student card", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        Student student = studentRepository.findById(dto.getStudentId())
                .orElseThrow(() -> ResourceNotFoundException.of("Student", dto.getStudentId()));

        validateIssueDateAfterMinimumAge(dto.getIssueDate(), student);

        studentCardMapper.updateEntityFromDTO(dto, entity);
        entity.setStudent(student);

        StudentCard updatedEntity = studentCardRepository.save(entity);
        return studentCardMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove uma carteira de estudante pelo id.
     *
     * @param id identificador da carteira a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir carteira com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se a carteira já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        StudentCard entity = studentCardRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Student card", id));

        ETagUtils.requireMatch(entity, ifMatch);

        studentCardRepository.delete(entity);
    }

    /**
     * Valida unicidade dos campos antes de salvar no banco.
     * Verifica cardNumber (único) e studentId (cada aluno só pode ter uma carteira — 1:1).
     * Acumula todos os erros e lança uma única ValidationException.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(StudentCardRequestDTO dto) {
        new ValidationErrors()
                .addIf(studentCardRepository.existsByCardNumber(dto.getCardNumber()),
                        "cardNumber: Card number already registered in the system")
                .addIf(studentCardRepository.existsByStudentId(dto.getStudentId()),
                        "studentId: This student already has a student card")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByCardNumberAndIdNot()
     * e existsByStudentIdAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, StudentCardRequestDTO dto) {
        new ValidationErrors()
                .addIf(studentCardRepository.existsByCardNumberAndIdNot(dto.getCardNumber(), id),
                        "cardNumber: Card number already registered in the system")
                .addIf(studentCardRepository.existsByStudentIdAndIdNot(dto.getStudentId(), id),
                        "studentId: This student already has a student card")
                .throwIfAny();
    }

    /**
     * Garante que a carteira não foi emitida antes de o aluno atingir a idade mínima plausível de
     * matrícula (MIN_ENROLLMENT_AGE) — sem essa checagem seria possível cadastrar issueDate quando o
     * aluno ainda era criança, mesmo passando pelo @Past/@PastOrPresent do DTO.
     *
     * @throws ValidationException se issueDate for anterior ao aluno completar a idade mínima
     */
    private void validateIssueDateAfterMinimumAge(LocalDate issueDate, Student student) {
        LocalDate earliestPlausibleIssueDate = student.getBirthDate().plusYears(MIN_ENROLLMENT_AGE);
        if (issueDate.isBefore(earliestPlausibleIssueDate)) {
            throw new ValidationException(List.of(
                    "issueDate: Issue date cannot be before the student turns " + MIN_ENROLLMENT_AGE + " years old"));
        }
    }
}
