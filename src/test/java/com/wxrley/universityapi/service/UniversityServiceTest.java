package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UniversityMapper;
import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.exception.PreconditionFailedException;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.UniversityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito) do {@link UniversityService}, com {@code UniversityRepository} e
 * {@code UniversityMapper} mockados.
 *
 * Exercita a lógica de negócio de cada operação CRUD: a paginação de {@code findAll} (envelopada em
 * {@code PageResponseDTO}), a resolução de FK em {@code findById}/{@code update}/{@code delete} via
 * {@code findById}-{@code orElseThrow} ({@code ResourceNotFoundException} quando o id não existe) e a validação
 * de unicidade da sigla — {@code existsByAcronym} no create e {@code existsByAcronymAndIdNot} no update, ambos
 * lançando {@code ValidationException} em duplicidade.
 *
 * Confirma também que nenhuma persistência ocorre nos caminhos de erro ({@code verify(..., never()).save/delete})
 * e que o update delega ao mapper via {@code updateEntityFromDTO} antes de salvar.
 *
 * Cobre ainda a pré-condição {@code If-Match} que update e delete passaram a exigir: o entity tag em dia
 * deixa passar, o coringa {@code *} também, e um defasado lança {@code PreconditionFailedException} antes
 * de a validação de unicidade ou a gravação chegarem a rodar.
 */
@ExtendWith(MockitoExtension.class)
class UniversityServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";
    // Entity tag de uma leitura anterior, defasado: alguém salvou por cima desde então.
    private static final String STALE_ETAG = "\"2\"";

    @Mock
    private UniversityRepository universityRepository;

    @Mock
    private UniversityMapper universityMapper;

    @InjectMocks
    private UniversityService universityService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");
        entity.setUniversityType(UniversityType.PUBLIC);

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");

        Page<University> page = new PageImpl<>(List.of(entity));

        when(universityRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(universityMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<UniversityResponseDTO> result = universityService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("University of Sao Paulo", result.getContent().get(0).getName());
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");
        entity.setUniversityType(UniversityType.PUBLIC);

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));
        when(universityMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        Versioned<UniversityResponseDTO> result = universityService.findById(id);

        // Assert
        assertNotNull(result);
        assertEquals(id, result.body().getId());
        assertEquals("University of Sao Paulo", result.body().getName());
        // A versão sobe junto com o DTO: é dela que o controller monta o ETag da resposta.
        assertEquals(CURRENT_VERSION, result.version());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> universityService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");
        entity.setUniversityType(UniversityType.PUBLIC);

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        when(universityRepository.existsByAcronym("USP")).thenReturn(false);
        when(universityMapper.toEntity(requestDTO)).thenReturn(entity);
        when(universityRepository.save(entity)).thenReturn(entity);
        when(universityMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        Versioned<UniversityResponseDTO> result = universityService.create(requestDTO);

        // Assert
        assertNotNull(result);
        assertEquals("University of Sao Paulo", result.body().getName());
        assertEquals("USP", result.body().getAcronym());
        assertEquals(UniversityType.PUBLIC, result.body().getUniversityType());
        assertEquals(CURRENT_VERSION, result.version());
        verify(universityRepository).save(entity);
    }

    @Test
    void create_ShouldThrowValidationException_WhenAcronymIsDuplicated() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("State University of Campinas");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        when(universityRepository.existsByAcronym("USP")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> universityService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Acronym already registered"));
        verify(universityRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");
        entity.setUniversityType(UniversityType.PUBLIC);

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo - Updated");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("University of Sao Paulo - Updated");
        responseDTO.setAcronym("USP");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));
        when(universityRepository.existsByAcronymAndIdNot("USP", id)).thenReturn(false);
        when(universityRepository.save(entity)).thenReturn(entity);
        when(universityMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        UniversityResponseDTO result = universityService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("University of Sao Paulo - Updated", result.getName());
        verify(universityMapper).updateEntityFromDTO(requestDTO, entity);
        verify(universityRepository).save(entity);
    }

    @Test
    void update_ShouldThrowPreconditionFailedException_WhenIfMatchIsStale() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo - Updated");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act & Assert
        assertThrows(PreconditionFailedException.class,
                () -> universityService.update(id, requestDTO, STALE_ETAG));

        // A pré-condição é conferida antes da unicidade e antes do mapper: sobre dados defasados, nem a
        // validação nem a gravação chegam a acontecer.
        verify(universityRepository, never()).existsByAcronymAndIdNot(any(), any());
        verify(universityMapper, never()).updateEntityFromDTO(any(), any());
        verify(universityRepository, never()).save(any());
    }

    @Test
    void update_ShouldAcceptWildcardIfMatch_BecauseRfc9110MatchesAnyCurrentRepresentation() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");
        entity.setAcronym("USP");

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo - Updated");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(id);

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));
        when(universityRepository.existsByAcronymAndIdNot("USP", id)).thenReturn(false);
        when(universityRepository.save(entity)).thenReturn(entity);
        when(universityMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act & Assert
        assertNotNull(universityService.update(id, requestDTO, "*"));
        verify(universityRepository).save(entity);
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        when(universityRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> universityService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(universityRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenAcronymBelongsToAnotherUniversity() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("State University of Campinas");
        entity.setAcronym("UNICAMP");

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("State University of Campinas");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));
        when(universityRepository.existsByAcronymAndIdNot("USP", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> universityService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Acronym already registered"));
        verify(universityRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act
        universityService.delete(id, CURRENT_ETAG);

        // Assert
        verify(universityRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowPreconditionFailedException_WhenIfMatchIsStale() {
        // Arrange
        UUID id = UUID.randomUUID();

        University entity = new University();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("University of Sao Paulo");

        when(universityRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act & Assert
        assertThrows(PreconditionFailedException.class,
                () -> universityService.delete(id, STALE_ETAG));

        verify(universityRepository, never()).delete(any());
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> universityService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(universityRepository, never()).delete(any());
    }
}
