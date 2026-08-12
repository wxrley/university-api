package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.StudentMapper;
import com.wxrley.universityapi.dto.mapper.TeacherMapper;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.exception.ConflictException;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.model.Student;
import com.wxrley.universityapi.model.Teacher;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito puro) do {@link EmployeeAssociationService}, com os repositórios e mappers
 * mockados — exercitam apenas a lógica de associação, sem contexto Spring.
 *
 * Cobrem as leituras paginadas de sub-recursos ({@code findTeachersByEmployee}, {@code findStudentsByEmployee})
 * envolvidas em {@code PageResponseDTO} e os fluxos de associação M2M employee↔teacher e employee↔student:
 * associar/desassociar com sucesso, {@code ResourceNotFoundException} quando algum id não existe,
 * {@code ConflictException} (409) ao associar um par já existente e {@code ResourceNotFoundException} (404) ao
 * desassociar um par inexistente.
 */
@ExtendWith(MockitoExtension.class)
class EmployeeAssociationServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private TeacherMapper teacherMapper;

    @Mock
    private StudentMapper studentMapper;

    @InjectMocks
    private EmployeeAssociationService employeeAssociationService;

    @Test
    void findTeachersByEmployee_ShouldReturnPageResponseDTO_WhenEmployeeIdExists() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        Teacher teacher = new Teacher();
        ReflectionTestUtils.setField(teacher, "id", UUID.randomUUID());
        teacher.setName("Roberto Oliveira");

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(teacher.getId());
        responseDTO.setName("Roberto Oliveira");

        Page<Teacher> page = new PageImpl<>(List.of(teacher));

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.findByEmployeesId(eq(employeeId), any())).thenReturn(page);
        when(teacherMapper.toResponseDTO(teacher)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<TeacherResponseDTO> result = employeeAssociationService.findTeachersByEmployee(employeeId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Roberto Oliveira", result.getContent().get(0).getName());
    }

    @Test
    void findTeachersByEmployee_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.findTeachersByEmployee(employeeId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
    }

    @Test
    void findStudentsByEmployee_ShouldReturnPageResponseDTO_WhenEmployeeIdExists() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        Student student = new Student();
        ReflectionTestUtils.setField(student, "id", UUID.randomUUID());
        student.setName("Gabriel Almeida");

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(student.getId());
        responseDTO.setName("Gabriel Almeida");

        Page<Student> page = new PageImpl<>(List.of(student));

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.findByEmployeesId(eq(employeeId), any())).thenReturn(page);
        when(studentMapper.toResponseDTO(student)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<StudentResponseDTO> result = employeeAssociationService.findStudentsByEmployee(employeeId, PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("Gabriel Almeida", result.getContent().get(0).getName());
    }

    @Test
    void findStudentsByEmployee_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.findStudentsByEmployee(employeeId, PageRequest.of(0, 10)));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
    }

    @Test
    void associateTeacher_ShouldAssociateSuccessfully_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(teacherRepository.existsEmployeeAssociation(teacherId, employeeId)).thenReturn(false);

        // Act
        employeeAssociationService.associateTeacher(employeeId, teacherId);

        // Assert
        verify(teacherRepository).addEmployee(teacherId, employeeId);
    }

    @Test
    void associateTeacher_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.associateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void associateTeacher_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.associateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void associateTeacher_ShouldThrowConflictException_WhenAlreadyAssociated() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(teacherRepository.existsEmployeeAssociation(teacherId, employeeId)).thenReturn(true);

        // Act & Assert
        ConflictException exception = assertThrows(ConflictException.class,
                () -> employeeAssociationService.associateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains("is already associated"));
        verify(teacherRepository, never()).addEmployee(any(), any());
    }

    @Test
    void disassociateTeacher_ShouldDisassociateSuccessfully_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(teacherRepository.existsEmployeeAssociation(teacherId, employeeId)).thenReturn(true);

        // Act
        employeeAssociationService.disassociateTeacher(employeeId, teacherId);

        // Assert
        verify(teacherRepository).removeEmployee(teacherId, employeeId);
    }

    @Test
    void disassociateTeacher_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void disassociateTeacher_ShouldThrowResourceNotFoundException_WhenTeacherIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains(teacherId.toString()));
        verify(teacherRepository, never()).save(any());
    }

    @Test
    void disassociateTeacher_ShouldThrowResourceNotFoundException_WhenNotAssociated() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(teacherRepository.existsById(teacherId)).thenReturn(true);
        when(teacherRepository.existsEmployeeAssociation(teacherId, employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateTeacher(employeeId, teacherId));

        assertTrue(exception.getMessage().contains("not found"));
        verify(teacherRepository, never()).removeEmployee(any(), any());
    }

    @Test
    void associateStudent_ShouldAssociateSuccessfully_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentRepository.existsEmployeeAssociation(studentId, employeeId)).thenReturn(false);

        // Act
        employeeAssociationService.associateStudent(employeeId, studentId);

        // Assert
        verify(studentRepository).addEmployee(studentId, employeeId);
    }

    @Test
    void associateStudent_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.associateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void associateStudent_ShouldThrowResourceNotFoundException_WhenStudentIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.associateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains(studentId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void associateStudent_ShouldThrowConflictException_WhenAlreadyAssociated() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentRepository.existsEmployeeAssociation(studentId, employeeId)).thenReturn(true);

        // Act & Assert
        ConflictException exception = assertThrows(ConflictException.class,
                () -> employeeAssociationService.associateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains("is already associated"));
        verify(studentRepository, never()).addEmployee(any(), any());
    }

    @Test
    void disassociateStudent_ShouldDisassociateSuccessfully_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentRepository.existsEmployeeAssociation(studentId, employeeId)).thenReturn(true);

        // Act
        employeeAssociationService.disassociateStudent(employeeId, studentId);

        // Assert
        verify(studentRepository).removeEmployee(studentId, employeeId);
    }

    @Test
    void disassociateStudent_ShouldThrowResourceNotFoundException_WhenEmployeeIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains(employeeId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void disassociateStudent_ShouldThrowResourceNotFoundException_WhenStudentIdDoesNotExist() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains(studentId.toString()));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void disassociateStudent_ShouldThrowResourceNotFoundException_WhenNotAssociated() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        when(employeeRepository.existsById(employeeId)).thenReturn(true);
        when(studentRepository.existsById(studentId)).thenReturn(true);
        when(studentRepository.existsEmployeeAssociation(studentId, employeeId)).thenReturn(false);

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> employeeAssociationService.disassociateStudent(employeeId, studentId));

        assertTrue(exception.getMessage().contains("not found"));
        verify(studentRepository, never()).removeEmployee(any(), any());
    }
}
