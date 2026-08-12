package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.StudentRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.StudentService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link StudentController}, com o {@code StudentService}
 * mockado via {@code @MockitoBean} e {@code TestSecurityConfig} importada com os filtros desativados
 * ({@code addFilters = false}), de modo a isolar a lógica do controller: mapeamento de status HTTP
 * (200/201/204/400/404), forma do JSON e a tradução das exceções de serviço pelo
 * {@code GlobalExceptionHandler} (por exemplo {@code ResourceNotFoundException} em 404).
 *
 * Cobre as listagens paginadas (todos, por departamento, por professor, funcionários de um aluno), busca
 * por id, criação, atualização e remoção. A validação {@code @Valid} do corpo é exercida com nome em
 * branco, CPF mal formatado, data de nascimento futura e {@code departmentId} nulo (todos 400); um caso
 * confirma que o orientador ({@code teacherId}) é opcional e sua ausência ainda resulta em 201, e outro que
 * o {@code institutionalEmail} chega ao service normalizado em minúsculas.
 */
@WebMvcTest(StudentController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class StudentControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private StudentService studentService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        PageResponseDTO<StudentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(studentService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/students")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Gabriel Almeida")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByDepartment_ShouldReturn200() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        PageResponseDTO<StudentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(studentService.findByDepartment(eq(departmentId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/students/by-department/{departmentId}", departmentId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Gabriel Almeida")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByTeacher_ShouldReturn200() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        PageResponseDTO<StudentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(studentService.findByTeacher(eq(teacherId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/students/by-teacher/{teacherId}", teacherId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Gabriel Almeida")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findEmployeesByStudent_ShouldReturn200() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        PageResponseDTO<EmployeeResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(studentService.findEmployeesByStudent(eq(studentId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/students/{studentId}/employees", studentId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Paulo Mendes")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Gabriel Almeida");

        when(studentService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/students/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.name").isEqualTo("Gabriel Almeida");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentService.findById(id))
                .thenThrow(new ResourceNotFoundException("Student with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/students/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldLowercaseInstitutionalEmail_WhenClientSendsMixedCase() {
        // O @Lowercase sustenta a unicidade case-sensitive do e-mail do aluno. O corpo vai como JSON cru
        // para o valor que trafega ficar à vista: é ele que a desserialização recebe.
        String body = """
                {
                    "name": "Gabriel Almeida",
                    "documentNumber": "52998224725",
                    "registrationNumber": "2024001",
                    "institutionalEmail": "Gabriel.Almeida@USP.BR",
                    "birthDate": "2000-03-15",
                    "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
                }
                """;

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        when(studentService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<StudentRequestDTO> captor = ArgumentCaptor.forClass(StudentRequestDTO.class);
        verify(studentService).create(captor.capture());
        assertEquals("gabriel.almeida@usp.br", captor.getValue().getInstitutionalEmail());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        when(studentService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Gabriel Almeida");
    }

    @Test
    void create_ShouldReturn400_WhenNameIsBlank() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenCpfFormatIsInvalid() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("123");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenBirthDateIsFuture() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2030, 1, 1));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenDepartmentIdIsNull() {
        // Arrange
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(null);
        requestDTO.setTeacherId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn201_WhenTeacherIdIsNull_AdvisorIsOptional() {
        // Arrange — orientador é opcional: criar aluno sem teacherId não é rejeitado na validação.
        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(null);

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        when(studentService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/students")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida - Updated");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Gabriel Almeida - Updated");

        when(studentService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/students/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Gabriel Almeida - Updated");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentRequestDTO requestDTO = new StudentRequestDTO();
        requestDTO.setName("Gabriel Almeida");
        requestDTO.setDocumentNumber("52998224725");
        requestDTO.setRegistrationNumber("2024001");
        requestDTO.setInstitutionalEmail("gabriel@usp.br");
        requestDTO.setBirthDate(LocalDate.of(2000, 3, 15));
        requestDTO.setDepartmentId(UUID.randomUUID());
        requestDTO.setTeacherId(UUID.randomUUID());

        when(studentService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("Student with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/students/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void delete_ShouldReturn204_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        doNothing().when(studentService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/students/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("Student with id " + id + " not found"))
                .when(studentService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/students/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }
}
