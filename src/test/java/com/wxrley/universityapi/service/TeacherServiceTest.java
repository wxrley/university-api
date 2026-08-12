package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.mapper.TeacherMapper;
import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StaffRepository;
import com.wxrley.universityapi.repository.TeacherRepository;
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
 * Testes unitários (Mockito) do {@link TeacherService}, com repositórios e mappers mockados, focados na
 * lógica de negócio sem subir contexto Spring.
 *
 * A estratégia isola o serviço e verifica a validação de unicidade, a resolução de referências (FK) via
 * {@code findById}-{@code orElseThrow} e as exceções lançadas. Por {@code Teacher} ser subtipo da hierarquia
 * JOINED {@code Staff}, as checagens de unicidade de {@code documentNumber}/{@code institutionalEmail} passam
 * pelo {@code StaffRepository} (escopo global entre todos os {@code Staff}), não pelo {@code TeacherRepository}.
 *
 * Cobre: listagem paginada ({@code findAll}, {@code findByDepartment} e {@code findEmployeesByTeacher} — esta
 * sobre o lado reverso da M2M via {@code findByTeachersId}), busca por id, criação e atualização (sucesso,
 * CPF/e-mail duplicados e departamento inexistente) e remoção, incluindo os caminhos de
 * {@code ResourceNotFoundException} e {@code ValidationException}.
 */
@ExtendWith(MockitoExtension.class)
class TeacherServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private StaffRepository staffRepository;

    @Mock
    private TeacherMapper teacherMapper;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private TeacherService teacherService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Roberto Oliveira");

        Page<Teacher> page = new PageImpl<>(List.of(entity));

        when(teacherRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(teacherMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<TeacherResponseDTO> result = teacherService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Roberto Oliveira", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldReturnPageResponseDTO() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Roberto Oliveira");

        Page<Teacher> page = new PageImpl<>(List.of(entity));

        when(departmentRepository.existsById(departmentId)).thenReturn(true);
        when(teacherRepository.findByDepartmentId(eq(departmentId), any(Pageable.class))).thenReturn(page);
        when(teacherMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<TeacherResponseDTO> result = teacherService.findByDepartment(departmentId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Roberto Oliveira", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        when(departmentRepository.existsById(departmentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.findByDepartment(departmentId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
    }

    @Test
    void findEmployeesByTeacher_ShouldReturnPageResponseDTO_WhenTeacherIdExists() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        Employee employee = new Employee();
        ReflectionTestUtils.setField(employee, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(employee, "version", CURRENT_VERSION);
        employee.setName("Paulo Mendes");

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(employee.getId());
        responseDTO.setName("Paulo Mendes");

        Page<Employee> page = new PageImpl<>(List.of(employee));

        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(employeeRepository.findByTeachersId(eq(teacherId), any(Pageable.class))).thenReturn(page);
        when(employeeMapper.toResponseDTO(employee)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<EmployeeResponseDTO> result = teacherService.findEmployeesByTeacher(teacherId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Paulo Mendes", result.getContent().get(0).getName());
    }

    @Test
    void findEmployeesByTeacher_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        when(teacherRepository.existsById(teacherId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.findEmployeesByTeacher(teacherId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Roberto Oliveira");

        when(teacherRepository.findById(id)).thenReturn(Optional.of(entity));
        when(teacherMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        TeacherResponseDTO result = teacherService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals(id, result.getId());
        assertEquals("Roberto Oliveira", result.getName());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(teacherRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(departmentId);

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");
        entity.setDocumentNumber("11122233344");
        entity.setDepartment(department);

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Roberto Oliveira");

        when(staffRepository.existsByDocumentNumber("11122233344")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("roberto@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherMapper.toEntity(requestDTO)).thenReturn(entity);
        when(teacherRepository.save(entity)).thenReturn(entity);
        when(teacherMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        TeacherResponseDTO result = teacherService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("Roberto Oliveira", result.getName());
        verify(teacherRepository).save(entity);
    }

    @Test
    void create_ShouldThrowValidationException_WhenCpfIsDuplicated() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Fernanda Costa");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("fernanda@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(staffRepository.existsByDocumentNumber("11122233344")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> teacherService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenEmailIsDuplicated() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Fernanda Costa");
        requestDTO.setDocumentNumber("55566677788");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(staffRepository.existsByDocumentNumber("55566677788")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("roberto@usp.br")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> teacherService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setDepartmentId(departmentId);

        when(staffRepository.existsByDocumentNumber("11122233344")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("roberto@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.create(requestDTO));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");
        entity.setDocumentNumber("11122233344");
        entity.setInstitutionalEmail("roberto@usp.br");

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira - Updated");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("POSTDOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(departmentId);

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Roberto Oliveira - Updated");

        when(teacherRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("11122233344", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("roberto@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherRepository.save(entity)).thenReturn(entity);
        when(teacherMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        TeacherResponseDTO result = teacherService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("Roberto Oliveira - Updated", result.getName());
        verify(teacherMapper).updateEntityFromDTO(requestDTO, entity);
        verify(teacherRepository).save(entity);
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(teacherRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenCpfBelongsToAnotherTeacher() {
        // Arrange
        UUID id = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");
        entity.setDocumentNumber("11122233344");
        entity.setInstitutionalEmail("roberto@usp.br");

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("55566677788");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(teacherRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("55566677788", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> teacherService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenEmailBelongsToAnotherTeacher() {
        // Arrange
        UUID id = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");
        entity.setDocumentNumber("11122233344");
        entity.setInstitutionalEmail("roberto@usp.br");

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("fernanda@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(teacherRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("11122233344", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("fernanda@usp.br", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> teacherService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");
        entity.setDocumentNumber("11122233344");
        entity.setInstitutionalEmail("roberto@usp.br");

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11122233344");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setDepartmentId(departmentId);

        when(teacherRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("11122233344", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("roberto@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Teacher entity = new Teacher();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Roberto Oliveira");

        when(teacherRepository.findByIdWithoutRelations(id)).thenReturn(Optional.of(entity));

        // Act
        teacherService.delete(id, CURRENT_ETAG);

        // Assert
        verify(teacherRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(teacherRepository.findByIdWithoutRelations(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> teacherService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(teacherRepository, never()).delete(any());
    }
}
