package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UniversityMapper;
import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Camada de serviço da entidade {@link University}: detém a lógica de negócio do CRUD e a paginação das
 * listagens.
 *
 * A unicidade da sigla (acronym) é validada aqui antes de persistir; a constraint unique do banco serve
 * apenas de fallback para race conditions.
 */
@Service
public class UniversityService {

    private final UniversityRepository universityRepository;
    private final UniversityMapper universityMapper;

    public UniversityService(UniversityRepository universityRepository,
                             UniversityMapper universityMapper) {
        this.universityRepository = universityRepository;
        this.universityMapper = universityMapper;
    }

    /**
     * Lista universidades de forma paginada, ordenando por {@code name} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de universidades no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<UniversityResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "name");
        Page<University> page = universityRepository.findAll(pageable);

        return PageResponseDTO.from(page, universityMapper::toResponseDTO);
    }

    /**
     * Busca uma universidade pelo id.
     *
     * @param id identificador da universidade
     * @return a universidade encontrada, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir universidade com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<UniversityResponseDTO> findById(UUID id) {
        University entity = universityRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("University", id));
        return new Versioned<>(universityMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria uma universidade, validando a unicidade da sigla antes de persistir.
     *
     * @param dto dados da universidade a criar
     * @return a universidade criada, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se a sigla já estiver cadastrada
     */
    @Transactional
    public Versioned<UniversityResponseDTO> create(UniversityRequestDTO dto) {
        validateUniqueness(dto);

        University entity = universityMapper.toEntity(dto);

        University savedEntity = universityRepository.save(entity);
        return new Versioned<>(universityMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza uma universidade existente, revalidando a unicidade da sigla (exceto contra ela mesma).
     *
     * @param id identificador da universidade a atualizar
     * @param dto novos dados da universidade
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return a universidade atualizada
     * @throws ResourceNotFoundException se não existir universidade com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se a universidade já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se a nova sigla já pertencer a outra universidade
     */
    @Transactional
    public UniversityResponseDTO update(UUID id, UniversityRequestDTO dto, String ifMatch) {
        University entity = universityRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("University", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto);

        universityMapper.updateEntityFromDTO(dto, entity);

        University updatedEntity = universityRepository.save(entity);
        return universityMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove uma universidade pelo id.
     *
     * Se houver departamentos vinculados, a FK do banco rejeita a remoção (convertida em 409 no
     * {@code GlobalExceptionHandler}) — não há cascade que apague os departamentos junto.
     *
     * @param id identificador da universidade a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir universidade com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se a universidade já não estiver na versão informada
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        University entity = universityRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("University", id));

        ETagUtils.requireMatch(entity, ifMatch);

        universityRepository.delete(entity);
    }

    /**
     * Valida unicidade da sigla antes de salvar (create) via existsByAcronym().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(UniversityRequestDTO dto) {
        new ValidationErrors()
                .addIf(universityRepository.existsByAcronym(dto.getAcronym()),
                        "acronym: Acronym already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByAcronymAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, UniversityRequestDTO dto) {
        new ValidationErrors()
                .addIf(universityRepository.existsByAcronymAndIdNot(dto.getAcronym(), id),
                        "acronym: Acronym already registered in the system")
                .throwIfAny();
    }
}
