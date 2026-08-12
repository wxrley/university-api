package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StaffRepository;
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
 * Testes unitários (Mockito puro) do {@link EmployeeService}, com os repositórios e o mapper mockados —
 * exercitam apenas a lógica de negócio do serviço, sem contexto Spring.
 *
 * Cobrem o CRUD: as leituras paginadas ({@code findAll}, {@code findByDepartment}) envolvidas em
 * {@code PageResponseDTO}, a busca unitária {@code findById}, a validação de unicidade global de CPF e e-mail
 * institucional via {@code StaffRepository} (no create e no update, este excluindo o próprio registro via
 * {@code existsBy...AndIdNot}), a resolução da FK de department por {@code findById}-{@code orElseThrow} e o
 * delete (que não desmonta as linhas M2M manualmente — essa limpeza fica a cargo do {@code ON DELETE CASCADE}
 * no banco). As associações M2M employee↔teacher/student são cobertas em {@code EmployeeAssociationServiceTest}.
 */
@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private StaffRepository staffRepository;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private EmployeeService employeeService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Paulo Mendes");

        Page<Employee> page = new PageImpl<>(List.of(entity));

        when(employeeRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(employeeMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<EmployeeResponseDTO> result = employeeService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Paulo Mendes", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldReturnPageResponseDTO() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Paulo Mendes");

        Page<Employee> page = new PageImpl<>(List.of(entity));

        when(departmentRepository.existsById(departmentId)).thenReturn(true);
        when(employeeRepository.findByDepartmentId(eq(departmentId), any(Pageable.class))).thenReturn(page);
        when(employeeMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<EmployeeResponseDTO> result = employeeService.findByDepartment(departmentId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Paulo Mendes", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        when(departmentRepository.existsById(departmentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.findByDepartment(departmentId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Paulo Mendes");

        when(employeeRepository.findById(id)).thenReturn(Optional.of(entity));
        when(employeeMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        EmployeeResponseDTO result = employeeService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals(id, result.getId());
        assertEquals("Paulo Mendes", result.getName());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(employeeRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(departmentId);

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");
        entity.setDocumentNumber("99988877766");
        entity.setDepartment(department);

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Paulo Mendes");

        when(staffRepository.existsByDocumentNumber("99988877766")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("paulo@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(employeeMapper.toEntity(requestDTO)).thenReturn(entity);
        when(employeeRepository.save(entity)).thenReturn(entity);
        when(employeeMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        EmployeeResponseDTO result = employeeService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("Paulo Mendes", result.getName());
        verify(employeeRepository).save(entity);
    }

    @Test
    void create_ShouldThrowValidationException_WhenCpfIsDuplicated() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Carla Santos");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("carla@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(staffRepository.existsByDocumentNumber("99988877766")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> employeeService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenEmailIsDuplicated() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Carla Santos");
        requestDTO.setDocumentNumber("44433322211");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(staffRepository.existsByDocumentNumber("44433322211")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("paulo@usp.br")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> employeeService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setDepartmentId(departmentId);

        when(staffRepository.existsByDocumentNumber("99988877766")).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmail("paulo@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.create(requestDTO));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");
        entity.setDocumentNumber("99988877766");
        entity.setInstitutionalEmail("paulo@usp.br");

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes - Updated");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_COORDINATOR");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(departmentId);

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Paulo Mendes - Updated");

        when(employeeRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("99988877766", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("paulo@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(employeeRepository.save(entity)).thenReturn(entity);
        when(employeeMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        EmployeeResponseDTO result = employeeService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("Paulo Mendes - Updated", result.getName());
        verify(employeeMapper).updateEntityFromDTO(requestDTO, entity);
        verify(employeeRepository).save(entity);
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(employeeRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenCpfBelongsToAnotherEmployee() {
        // Arrange
        UUID id = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");
        entity.setDocumentNumber("99988877766");
        entity.setInstitutionalEmail("paulo@usp.br");

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("44433322211");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(employeeRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("44433322211", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> employeeService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenEmailBelongsToAnotherEmployee() {
        // Arrange
        UUID id = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");
        entity.setDocumentNumber("99988877766");
        entity.setInstitutionalEmail("paulo@usp.br");

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("carla@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(employeeRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("99988877766", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("carla@usp.br", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> employeeService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");
        entity.setDocumentNumber("99988877766");
        entity.setInstitutionalEmail("paulo@usp.br");

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("99988877766");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setDepartmentId(departmentId);

        when(employeeRepository.findById(id)).thenReturn(Optional.of(entity));
        when(staffRepository.existsByDocumentNumberAndIdNot("99988877766", id)).thenReturn(false);
        when(staffRepository.existsByInstitutionalEmailAndIdNot("paulo@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Employee entity = new Employee();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Paulo Mendes");

        when(employeeRepository.findByIdWithoutRelations(id)).thenReturn(Optional.of(entity));

        // Act
        employeeService.delete(id, CURRENT_ETAG);

        // Assert — a limpeza das M2M é do banco (ON DELETE CASCADE), não mais do service.
        verify(employeeRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(employeeRepository.findByIdWithoutRelations(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(employeeRepository, never()).delete(any());
    }
}
