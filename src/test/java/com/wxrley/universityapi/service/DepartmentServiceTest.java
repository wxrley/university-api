package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.DepartmentMapper;
import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.StaffRepository;
import com.wxrley.universityapi.repository.UniversityRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito) do {@link DepartmentService}, com {@code DepartmentRepository},
 * {@code UniversityRepository}, {@code StaffRepository} e {@code DepartmentMapper} mockados.
 *
 * Exercitam a lógica de negócio de forma isolada: paginação em {@code findAll} e {@code findByUniversity}
 * (incluindo o guard que exige uma universidade existente), busca por id e os fluxos de
 * {@code create}/{@code update}/{@code delete}. Cobrem a validação de unicidade de sigla e e-mail de contato
 * (acumulada em {@code ValidationException}, com a variante {@code ...AndIdNot} no update para ignorar o
 * próprio registro) e a resolução das referências por {@code findById}-{@code orElseThrow}, gerando
 * {@code ResourceNotFoundException} para universidade ou chefe inexistentes. O chefe é resolvido como qualquer
 * {@code Staff} via {@code StaffRepository}, refletindo o {@code head} polimórfico; um {@code ArgumentCaptor}
 * confirma que universidade e chefe resolvido são gravados na entidade antes do save.
 */
@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UniversityRepository universityRepository;

    @Mock
    private StaffRepository staffRepository;

    @Mock
    private DepartmentMapper departmentMapper;

    @InjectMocks
    private DepartmentService departmentService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Department of Computer Science");
        responseDTO.setAcronym("DCS");

        Page<Department> page = new PageImpl<>(List.of(entity));

        when(departmentRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(departmentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<DepartmentResponseDTO> result = departmentService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Department of Computer Science", result.getContent().get(0).getName());
    }

    @Test
    void findByUniversity_ShouldReturnPageResponseDTO() {
        // Arrange
        UUID universityId = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Department of Computer Science");

        Page<Department> page = new PageImpl<>(List.of(entity));

        when(universityRepository.existsById(universityId)).thenReturn(true);
        when(departmentRepository.findByUniversityId(eq(universityId), any(Pageable.class))).thenReturn(page);
        when(departmentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<DepartmentResponseDTO> result = departmentService.findByUniversity(universityId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Department of Computer Science", result.getContent().get(0).getName());
    }

    @Test
    void findByUniversity_ShouldThrowResourceNotFoundException_WhenUniversityIdDoesNotExist() {
        // Arrange
        UUID universityId = UUID.randomUUID();

        when(universityRepository.existsById(universityId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.findByUniversity(universityId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(universityId.toString()));
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        // headName é resolvido pelo DepartmentMapper (head.name); aqui o mapper é mockado.
        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Department of Computer Science");
        responseDTO.setHeadName("Roberto Oliveira");

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        DepartmentResponseDTO result = departmentService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals("Department of Computer Science", result.getName());
        assertEquals("Roberto Oliveira", result.getHeadName());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(departmentRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID universityId = UUID.randomUUID();
        UUID headId = UUID.randomUUID();

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setContactEmail("dcs@usp.br");
        requestDTO.setUniversityId(universityId);
        requestDTO.setHeadId(headId);

        University university = new University();
        ReflectionTestUtils.setField(university, "id", universityId);
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);
        university.setName("University of Sao Paulo");

        Teacher head = new Teacher();
        ReflectionTestUtils.setField(head, "id", headId);
        ReflectionTestUtils.setField(head, "version", CURRENT_VERSION);
        head.setName("Roberto Oliveira");

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");
        entity.setUniversity(university);

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Department of Computer Science");
        responseDTO.setAcronym("DCS");

        when(departmentRepository.existsByAcronym("DCS")).thenReturn(false);
        when(departmentRepository.existsByContactEmail("dcs@usp.br")).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.of(university));
        when(staffRepository.findById(headId)).thenReturn(Optional.of(head));
        when(departmentMapper.toEntity(requestDTO)).thenReturn(entity);
        when(departmentRepository.save(entity)).thenReturn(entity);
        when(departmentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        DepartmentResponseDTO result = departmentService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("Department of Computer Science", result.getName());
        assertEquals("DCS", result.getAcronym());

        // O chefe resolvido e a universidade devem ser gravados na entidade antes do save.
        ArgumentCaptor<Department> savedCaptor = ArgumentCaptor.forClass(Department.class);
        verify(departmentRepository).save(savedCaptor.capture());
        assertEquals(university, savedCaptor.getValue().getUniversity());
        assertEquals(head, savedCaptor.getValue().getHead());
    }

    @Test
    void create_ShouldThrowValidationException_WhenAcronymIsDuplicated() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Mathematics");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentRepository.existsByAcronym("DCS")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> departmentService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Acronym already registered"));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenContactEmailIsDuplicated() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Mathematics");
        requestDTO.setAcronym("DM");
        requestDTO.setContactEmail("dcs@usp.br");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentRepository.existsByAcronym("DM")).thenReturn(false);
        when(departmentRepository.existsByContactEmail("dcs@usp.br")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> departmentService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Contact email already registered"));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenUniversityIdDoesNotExist() {
        // Arrange
        UUID universityId = UUID.randomUUID();

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);

        when(departmentRepository.existsByAcronym("DCS")).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.create(requestDTO));

        assertTrue(exception.getMessage().contains(universityId.toString()));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenHeadIdDoesNotExist() {
        // Arrange
        UUID universityId = UUID.randomUUID();
        UUID headId = UUID.randomUUID();

        University university = new University();
        ReflectionTestUtils.setField(university, "id", universityId);
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);
        requestDTO.setHeadId(headId);

        when(departmentRepository.existsByAcronym("DCS")).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.of(university));
        when(staffRepository.findById(headId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.create(requestDTO));

        assertTrue(exception.getMessage().contains(headId.toString()));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID universityId = UUID.randomUUID();

        University university = new University();
        ReflectionTestUtils.setField(university, "id", universityId);
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science - Updated");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Department of Computer Science - Updated");

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DCS", id)).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.of(university));
        when(departmentRepository.save(entity)).thenReturn(entity);
        when(departmentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        DepartmentResponseDTO result = departmentService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("Department of Computer Science - Updated", result.getName());
        verify(departmentMapper).updateEntityFromDTO(requestDTO, entity);
        verify(departmentRepository).save(entity);
    }

    @Test
    void update_ShouldClearHead_WhenHeadIdIsAbsent() {
        // Arrange — departamento COM chefe, e um corpo de PUT sem headId
        UUID id = UUID.randomUUID();
        UUID universityId = UUID.randomUUID();

        University university = new University();
        ReflectionTestUtils.setField(university, "id", universityId);
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);

        Teacher currentHead = new Teacher();
        ReflectionTestUtils.setField(currentHead, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(currentHead, "version", CURRENT_VERSION);

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");
        entity.setHead(currentHead);

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);
        // headId deliberadamente ausente

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DCS", id)).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.of(university));
        when(departmentRepository.save(entity)).thenReturn(entity);
        when(departmentMapper.toResponseDTO(entity)).thenReturn(new DepartmentResponseDTO());

        // Act
        departmentService.update(id, requestDTO, CURRENT_ETAG);

        // Assert — o PUT é substituição total: sem headId no corpo o departamento fica sem chefia, e essa é
        // a única forma de o cliente desfazer a associação. Sem id para resolver, o StaffRepository nem é
        // consultado.
        assertNull(entity.getHead());
        verifyNoInteractions(staffRepository);
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenAcronymBelongsToAnotherDepartment() {
        // Arrange
        UUID id = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Mathematics");
        entity.setAcronym("DM");

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Mathematics");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DCS", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> departmentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Acronym already registered"));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenContactEmailBelongsToAnotherDepartment() {
        // Arrange
        UUID id = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Mathematics");
        entity.setAcronym("DM");

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Mathematics");
        requestDTO.setAcronym("DM");
        requestDTO.setContactEmail("dcs@usp.br");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DM", id)).thenReturn(false);
        when(departmentRepository.existsByContactEmailAndIdNot("dcs@usp.br", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> departmentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Contact email already registered"));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenUniversityIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID universityId = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DCS", id)).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(universityId.toString()));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenHeadIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID universityId = UUID.randomUUID();
        UUID headId = UUID.randomUUID();

        University university = new University();
        ReflectionTestUtils.setField(university, "id", universityId);
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");
        entity.setAcronym("DCS");

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(universityId);
        requestDTO.setHeadId(headId);

        when(departmentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(departmentRepository.existsByAcronymAndIdNot("DCS", id)).thenReturn(false);
        when(universityRepository.findById(universityId)).thenReturn(Optional.of(university));
        when(staffRepository.findById(headId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(headId.toString()));
        verify(departmentRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Department entity = new Department();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Department of Computer Science");

        when(departmentRepository.findByIdWithoutRelations(id)).thenReturn(Optional.of(entity));

        // Act
        departmentService.delete(id, CURRENT_ETAG);

        // Assert
        verify(departmentRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(departmentRepository.findByIdWithoutRelations(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> departmentService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(departmentRepository, never()).delete(any());
    }
}
