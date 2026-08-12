package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.EmployeeMapper;
import com.wxrley.universityapi.dto.mapper.StudentMapper;
import com.wxrley.universityapi.dto.request.StudentRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.Department;
import com.wxrley.universityapi.model.Employee;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.Teacher;
import com.wxrley.universityapi.repository.DepartmentRepository;
import com.wxrley.universityapi.repository.EmployeeRepository;
import com.wxrley.universityapi.repository.StudentRepository;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes de unidade (Mockito puro) do {@link StudentService}, com repositórios e mappers mockados.
 *
 * Exercitam a lógica de negócio isolada da persistência: a validação de unicidade de {@code documentNumber},
 * {@code registrationNumber} e {@code institutionalEmail} (no create e no update, este via {@code ...AndIdNot}
 * para excluir o próprio registro), a resolução de referências por {@code findById().orElseThrow()} para
 * department e teacher, e as exceções resultantes ({@code ValidationException} em duplicidade,
 * {@code ResourceNotFoundException} para id inexistente).
 *
 * Cobrem também o vínculo opcional de orientador nas duas pontas: no create, {@code teacherId} null
 * curto-circuita {@code resolveTeacher} e grava o aluno sem teacher; no update, a mesma ausência desfaz uma
 * orientação existente — a única forma de o cliente removê-la. Nenhuma das duas dispara busca no
 * repositório de professor. Incluem as leituras paginadas
 * ({@code findAll}, {@code findByDepartment}, {@code findByTeacher} e a trilha M2M {@code findEmployeesByStudent}),
 * cada uma com seu caminho de id de filtro inexistente, além de {@code findById} e {@code delete}.
 */
@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private StudentMapper studentMapper;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private StudentService studentService;

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Gabriel Almeida");

        Page<Student> page = new PageImpl<>(List.of(entity));

        when(studentRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<StudentResponseDTO> result = studentService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Gabriel Almeida", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldReturnPageResponseDTO() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Gabriel Almeida");

        Page<Student> page = new PageImpl<>(List.of(entity));

        when(departmentRepository.existsById(departmentId)).thenReturn(true);
        when(studentRepository.findByDepartmentId(eq(departmentId), any(Pageable.class))).thenReturn(page);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<StudentResponseDTO> result = studentService.findByDepartment(departmentId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Gabriel Almeida", result.getContent().get(0).getName());
    }

    @Test
    void findByDepartment_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        when(departmentRepository.existsById(departmentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.findByDepartment(departmentId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
    }

    @Test
    void findByTeacher_ShouldReturnPageResponseDTO() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Gabriel Almeida");

        Page<Student> page = new PageImpl<>(List.of(entity));

        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(studentRepository.findByTeacherId(eq(teacherId), any(Pageable.class))).thenReturn(page);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<StudentResponseDTO> result = studentService.findByTeacher(teacherId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Gabriel Almeida", result.getContent().get(0).getName());
    }

    @Test
    void findByTeacher_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        when(teacherRepository.existsById(teacherId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.findByTeacher(teacherId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
    }

    @Test
    void findEmployeesByStudent_ShouldReturnPageResponseDTO_WhenStudentIdExists() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        Employee employee = new Employee();
        ReflectionTestUtils.setField(employee, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(employee, "version", CURRENT_VERSION);
        employee.setName("Paulo Mendes");

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(employee.getId());
        responseDTO.setName("Paulo Mendes");

        Page<Employee> page = new PageImpl<>(List.of(employee));

        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(employeeRepository.findByStudentsId(eq(studentId), any(Pageable.class))).thenReturn(page);
        when(employeeMapper.toResponseDTO(employee)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<EmployeeResponseDTO> result = studentService.findEmployeesByStudent(studentId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Paulo Mendes", result.getContent().get(0).getName());
    }

    @Test
    void findEmployeesByStudent_ShouldThrowResourceNotFoundException_WhenStudentIdDoesNotExist() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        when(studentRepository.existsById(studentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.findEmployeesByStudent(studentId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(studentId.toString()));
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Gabriel Almeida");

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentResponseDTO result = studentService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals(id, result.getId());
        assertEquals("Gabriel Almeida", result.getName());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID departmentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(teacherId);

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Teacher teacher = new Teacher();
        ReflectionTestUtils.setField(teacher, "id", teacherId);
        ReflectionTestUtils.setField(teacher, "version", CURRENT_VERSION);

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDepartment(department);
        entity.setTeacher(teacher);

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setName("Gabriel Almeida");

        when(studentRepository.existsByDocumentNumber("12312312312")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmail("gabriel@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherRepository.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(studentMapper.toEntity(requestDTO)).thenReturn(entity);
        when(studentRepository.save(entity)).thenReturn(entity);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentResponseDTO result = studentService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("Gabriel Almeida", result.getName());
        verify(studentRepository).save(entity);
    }

    @Test
    void create_ShouldSaveWithoutTeacher_WhenTeacherIdIsNull() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(null);

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDepartment(department);

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(entity.getId());

        when(studentRepository.existsByDocumentNumber("12312312312")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmail("gabriel@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(studentMapper.toEntity(requestDTO)).thenReturn(entity);
        when(studentRepository.save(entity)).thenReturn(entity);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        studentService.create(requestDTO);

        // Assert — teacherId null curto-circuita resolveTeacher: nenhuma busca de teacher, aluno sem orientador.
        verify(teacherRepository, never()).findById(any());
        assertNull(entity.getTeacher());
        verify(studentRepository).save(entity);
    }

    @Test
    void create_ShouldThrowValidationException_WhenCpfIsDuplicated() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Marina Souza");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024002");
        requestDTO.setInstitutionalEmail("marina@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.existsByDocumentNumber("12312312312")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenRegistrationNumberIsDuplicated() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Marina Souza");
        requestDTO.setDocumentNumber("32132132132");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("marina@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.existsByDocumentNumber("32132132132")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024001")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Registration number already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowValidationException_WhenEmailIsDuplicated() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Marina Souza");
        requestDTO.setDocumentNumber("32132132132");
        requestDTO.setRegistrationNumber("2024002");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.existsByDocumentNumber("32132132132")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024002")).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmail("gabriel@usp.br")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.existsByDocumentNumber("12312312312")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmail("gabriel@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.create(requestDTO));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID departmentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(teacherId);

        when(studentRepository.existsByDocumentNumber("12312312312")).thenReturn(false);
        when(studentRepository.existsByRegistrationNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmail("gabriel@usp.br")).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherRepository.findById(teacherId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.create(requestDTO));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Teacher teacher = new Teacher();
        ReflectionTestUtils.setField(teacher, "id", teacherId);
        ReflectionTestUtils.setField(teacher, "version", CURRENT_VERSION);

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida - Updated");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(teacherId);

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Gabriel Almeida - Updated");

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024001", id)).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherRepository.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(studentRepository.save(entity)).thenReturn(entity);
        when(studentMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        StudentResponseDTO result = studentService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals("Gabriel Almeida - Updated", result.getName());
        verify(studentMapper).updateEntityFromDTO(requestDTO, entity);
        verify(studentRepository).save(entity);
    }

    @Test
    void update_ShouldClearTeacher_WhenTeacherIdIsAbsent() {
        // Arrange — aluno COM orientador, e um corpo de PUT sem teacherId
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Teacher currentAdvisor = new Teacher();
        ReflectionTestUtils.setField(currentAdvisor, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(currentAdvisor, "version", CURRENT_VERSION);

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");
        entity.setTeacher(currentAdvisor);

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(departmentId);
        // teacherId deliberadamente ausente

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024001", id)).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(studentRepository.save(entity)).thenReturn(entity);
        when(studentMapper.toResponseDTO(entity)).thenReturn(new StudentResponseDTO());

        // Act
        studentService.update(id, requestDTO, CURRENT_ETAG);

        // Assert — o PUT é substituição total: sem teacherId no corpo o aluno fica sem orientador, e essa é
        // a única forma de o cliente desfazer a orientação. Sem id para resolver, o repositório de professor
        // não é consultado.
        assertNull(entity.getTeacher());
        verify(teacherRepository, never()).findById(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenCpfBelongsToAnotherStudent() {
        // Arrange
        UUID id = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("32132132132");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("32132132132", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Document number already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenRegistrationBelongsToAnotherStudent() {
        // Arrange
        UUID id = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024002");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024002", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Registration number already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenEmailBelongsToAnotherStudent() {
        // Arrange
        UUID id = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("marina@usp.br");
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024001", id)).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmailAndIdNot("marina@usp.br", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Institutional email already registered"));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenDepartmentIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024001", id)).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(departmentId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();
        UUID departmentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", departmentId);
        ReflectionTestUtils.setField(department, "version", CURRENT_VERSION);

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");
        entity.setDocumentNumber("12312312312");
        entity.setRegistrationNumber("2024001");
        entity.setInstitutionalEmail("gabriel@usp.br");

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("12312312312");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setDepartmentId(departmentId);
        requestDTO.setTeacherId(teacherId);

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));
        when(studentRepository.existsByDocumentNumberAndIdNot("12312312312", id)).thenReturn(false);
        when(studentRepository.existsByRegistrationNumberAndIdNot("2024001", id)).thenReturn(false);
        when(studentRepository.existsByInstitutionalEmailAndIdNot("gabriel@usp.br", id)).thenReturn(false);
        when(departmentRepository.findById(departmentId)).thenReturn(Optional.of(department));
        when(teacherRepository.findById(teacherId)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        Student entity = new Student();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setName("Gabriel Almeida");

        when(studentRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act
        studentService.delete(id, CURRENT_ETAG);

        // Assert
        verify(studentRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> studentService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(studentRepository, never()).delete(any());
    }
}
