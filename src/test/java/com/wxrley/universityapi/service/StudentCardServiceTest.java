package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.StudentCardMapper;
import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentCardResponseDTO;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.StudentCard;
import com.wxrley.universityapi.repository.StudentCardRepository;
import com.wxrley.universityapi.repository.StudentRepository;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito) do {@link StudentCardService}, com os repositórios ({@code StudentCardRepository},
 * {@code StudentRepository}) e o {@code StudentCardMapper} mockados.
 *
 * Exercita o CRUD e a dupla unicidade da carteira: além do {@code cardNumber} único, valida o vínculo 1:1 com
 * o aluno — na criação rejeita um aluno que já possui carteira ({@code existsByStudentId}) e, no update, a
 * checagem exclui o próprio registro ({@code existsByStudentIdAndIdNot}). Confirma ainda a resolução da FK do
 * aluno via {@code findById}-{@code orElseThrow} e a plausibilidade de {@code issueDate} contra o
 * {@code birthDate} do aluno ({@code validateIssueDateAfterMinimumAge}).
 *
 * Cenários: leitura paginada, por id e pelo aluno dono ({@code findByStudent}, incluindo aluno inexistente e
 * aluno sem carteira); criação válida; duplicidade de {@code cardNumber}; aluno já com carteira; aluno
 * inexistente; {@code issueDate} anterior à idade mínima; update válido; update com id inexistente,
 * {@code cardNumber} de outra carteira, aluno já vinculado a outra carteira e {@code issueDate} anterior à
 * idade mínima; e remoção com id presente e ausente. Os caminhos de exceção asseguram que
 * {@code save}/{@code delete} não são invocados ({@code verify never}).
 */
@ExtendWith(MockitoExtension.class)
class StudentCardServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private StudentCardRepository studentCardRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private StudentCardMapper studentCardMapper;

    @InjectMocks
    private StudentCardService studentCardService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setCardNumber("CARD-USP-001");

        Page<StudentCard> page = new PageImpl<>(List.of(entity));

        when(studentCardRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(studentCardMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<StudentCardResponseDTO> result = studentCardService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("CARD-USP-001", result.getContent().get(0).getCardNumber());
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(id);
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentCardMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentCardResponseDTO result = studentCardService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals(id, result.getId());
        assertEquals("CARD-USP-001", result.getCardNumber());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentCardRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void findByStudent_ShouldReturnResponseDTO_WhenStudentHasCard() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentCardRepository.findByStudentId(studentId)).thenReturn(Optional.of(entity));
        when(studentCardMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentCardResponseDTO result = studentCardService.findByStudent(studentId).body();

        // Assert
        assertNotNull(result);
        assertEquals("CARD-USP-001", result.getCardNumber());
    }

    @Test
    void findByStudent_ShouldThrowResourceNotFoundException_WhenStudentDoesNotExist() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        when(studentRepository.existsById(studentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.findByStudent(studentId));

        assertTrue(exception.getMessage().contains(studentId.toString()));
        verify(studentCardRepository, never()).findByStudentId(any());
    }

    @Test
    void findByStudent_ShouldThrowResourceNotFoundException_WhenStudentHasNoCard() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentCardRepository.findByStudentId(studentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.findByStudent(studentId));

        assertTrue(exception.getMessage().contains(studentId.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2028, 3, 1));
        requestDTO.setStudentId(studentId);

        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", studentId);
        ReflectionTestUtils.setField(student, "version", CURRENT_VERSION);
        student.setBirthDate(LocalDate.of(2005, 5, 20));

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");
        entity.setStudent(student);

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentCardRepository.existsByCardNumber("CARD-USP-001")).thenReturn(false);
        when(studentCardRepository.existsByStudentId(studentId)).thenReturn(false);
        when(studentRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(studentCardMapper.toEntity(requestDTO)).thenReturn(entity);
        when(studentCardRepository.save(entity)).thenReturn(entity);
        when(studentCardMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentCardResponseDTO result = studentCardService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("CARD-USP-001", result.getCardNumber());
        verify(studentCardRepository).save(entity);
    }

    @Test
    void create_ShouldThrowValidationException_WhenCardNumberIsDuplicated() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setStudentId(UUID.randomUUID());

        when(studentCardRepository.existsByCardNumber("CARD-USP-001")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Card number already registered"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenStudentAlreadyHasCard() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-002");
        requestDTO.setStudentId(studentId);

        when(studentCardRepository.existsByCardNumber("CARD-USP-002")).thenReturn(false);
        when(studentCardRepository.existsByStudentId(studentId)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("already has a student card"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenStudentIdDoesNotExist() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setStudentId(studentId);

        when(studentCardRepository.existsByCardNumber("CARD-USP-001")).thenReturn(false);
        when(studentCardRepository.existsByStudentId(studentId)).thenReturn(false);
        when(studentRepository.findById(studentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.create(requestDTO));

        assertTrue(exception.getMessage().contains(studentId.toString()));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenIssueDatePrecedesMinimumAge() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-003");
        requestDTO.setIssueDate(LocalDate.of(2010, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2020, 3, 1));
        requestDTO.setStudentId(studentId);

        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", studentId);
        ReflectionTestUtils.setField(student, "version", CURRENT_VERSION);
        student.setBirthDate(LocalDate.of(2005, 5, 20)); // ~4 anos na data de emissão

        when(studentCardRepository.existsByCardNumber("CARD-USP-003")).thenReturn(false);
        when(studentCardRepository.existsByStudentId(studentId)).thenReturn(false);
        when(studentRepository.findById(studentId)).thenReturn(Optional.of(student));

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Issue date cannot be before"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", studentId);
        ReflectionTestUtils.setField(student, "version", CURRENT_VERSION);
        student.setBirthDate(LocalDate.of(2005, 5, 20));

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001-UPDATED");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2029, 3, 1));
        requestDTO.setStudentId(studentId);

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(id);
        responseDTO.setCardNumber("CARD-USP-001-UPDATED");

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-001-UPDATED", id)).thenReturn(false);
        when(studentCardRepository.existsByStudentIdAndIdNot(studentId, id)).thenReturn(false);
        when(studentRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(studentCardRepository.save(entity)).thenReturn(entity);
        when(studentCardMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentCardResponseDTO result = studentCardService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("CARD-USP-001-UPDATED", result.getCardNumber());
        verify(studentCardMapper).updateEntityFromDTO(requestDTO, entity);
        verify(studentCardRepository).save(entity);
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setStudentId(UUID.randomUUID());

        when(studentCardRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenCardNumberBelongsToAnotherCard() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-002");

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setStudentId(UUID.randomUUID());

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-001", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Card number already registered"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenStudentIdBelongsToAnotherCard() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-002");

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-002");
        requestDTO.setStudentId(UUID.randomUUID());

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-002", id)).thenReturn(false);
        when(studentCardRepository.existsByStudentIdAndIdNot(requestDTO.getStudentId(), id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("already has a student card"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenIssueDatePrecedesMinimumAge() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", studentId);
        ReflectionTestUtils.setField(student, "version", CURRENT_VERSION);
        student.setBirthDate(LocalDate.of(2005, 5, 20)); // ~4 anos na data de emissão

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setIssueDate(LocalDate.of(2010, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2020, 3, 1));
        requestDTO.setStudentId(studentId);

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentCardRepository.existsByCardNumberAndIdNot("CARD-USP-001", id)).thenReturn(false);
        when(studentCardRepository.existsByStudentIdAndIdNot(studentId, id)).thenReturn(false);
        when(studentRepository.findById(studentId)).thenReturn(Optional.of(student));

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentCardService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Issue date cannot be before"));
        verify(studentCardRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCard entity = new StudentCard();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setCardNumber("CARD-USP-001");

        when(studentCardRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act
        studentCardService.delete(id, CURRENT_ETAG);

        // Assert
        verify(studentCardRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentCardRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentCardService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(studentCardRepository, never()).delete(any());
    }
}
