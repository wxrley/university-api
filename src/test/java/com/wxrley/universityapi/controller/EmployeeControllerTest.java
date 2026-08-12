package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.EmployeeAssociationService;
import com.wxrley.universityapi.service.EmployeeService;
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
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link EmployeeController}, com o {@code EmployeeService} e o
 * {@code EmployeeAssociationService} mockados via {@code @MockitoBean} e {@code TestSecurityConfig} importada
 * com os filtros desativados
 * ({@code addFilters = false}), de modo a exercitar apenas a lógica do controller (mapeamento de status
 * HTTP, validação {@code @Valid} e formato do JSON), não a autorização.
 *
 * Cobre o CRUD (200/201/204), o 404 traduzido de {@code ResourceNotFoundException} lançada pelo serviço e
 * os casos de {@code @Valid} que resultam em 400 (nome em branco, CPF mal formatado, {@code position} nulo
 * e {@code departmentId} nulo). Valida também as listagens paginadas de sub-recursos (professores e alunos
 * por funcionário) e os endpoints de associação/desassociação muitos-para-muitos com professores e alunos,
 * que retornam 204.
 */
@WebMvcTest(EmployeeController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class EmployeeControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private EmployeeService employeeService;

    @MockitoBean
    private EmployeeAssociationService employeeAssociationService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        PageResponseDTO<EmployeeResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(employeeService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/employees")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Paulo Mendes")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByDepartment_ShouldReturn200() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        PageResponseDTO<EmployeeResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(employeeService.findByDepartment(eq(departmentId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/employees/by-department/{departmentId}", departmentId)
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

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Paulo Mendes");

        when(employeeService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/employees/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.name").isEqualTo("Paulo Mendes");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(employeeService.findById(id))
                .thenThrow(new ResourceNotFoundException("Employee with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/employees/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldLowercaseInstitutionalEmail_WhenClientSendsMixedCase() {
        // O @Lowercase sustenta a unicidade case-sensitive do e-mail, que é GLOBAL entre funcionários e
        // professores (constraint na tabela staff). O corpo vai como JSON cru para o valor que trafega ficar
        // à vista: é ele que a desserialização recebe.
        String body = """
                {
                    "name": "Paulo Mendes",
                    "documentNumber": "11122233396",
                    "institutionalEmail": "Paulo.Mendes@USP.BR",
                    "position": "IT_ANALYST",
                    "contractType": "PERMANENT",
                    "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
                }
                """;

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        when(employeeService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<EmployeeRequestDTO> captor = ArgumentCaptor.forClass(EmployeeRequestDTO.class);
        verify(employeeService).create(captor.capture());
        assertEquals("paulo.mendes@usp.br", captor.getValue().getInstitutionalEmail());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        when(employeeService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Paulo Mendes");
    }

    @Test
    void create_ShouldReturn400_WhenNameIsBlank() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenCpfFormatIsInvalid() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("123");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenPositionIsNull() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition(null);
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenDepartmentIdIsNull() {
        // Arrange
        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(null);

        // Act & Assert
        client.post().uri("/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes - Updated");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_COORDINATOR");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Paulo Mendes - Updated");

        when(employeeService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/employees/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Paulo Mendes - Updated");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        EmployeeRequestDTO requestDTO = new EmployeeRequestDTO();
        requestDTO.setName("Paulo Mendes");
        requestDTO.setDocumentNumber("11122233396");
        requestDTO.setInstitutionalEmail("paulo@usp.br");
        requestDTO.setPosition("IT_ANALYST");
        requestDTO.setContractType("PERMANENT");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(employeeService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("Employee with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/employees/{id}", id)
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

        doNothing().when(employeeService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/employees/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("Employee with id " + id + " not found"))
                .when(employeeService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/employees/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void findTeachersByEmployee_ShouldReturn200() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Roberto Oliveira");

        PageResponseDTO<TeacherResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(employeeAssociationService.findTeachersByEmployee(eq(employeeId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/employees/{employeeId}/teachers", employeeId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Roberto Oliveira")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findStudentsByEmployee_ShouldReturn200() {
        // Arrange
        UUID employeeId = UUID.randomUUID();

        StudentResponseDTO responseDTO = new StudentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Gabriel Almeida");

        PageResponseDTO<StudentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(employeeAssociationService.findStudentsByEmployee(eq(employeeId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/employees/{employeeId}/students", employeeId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Gabriel Almeida")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void associateTeacher_ShouldReturn204_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        doNothing().when(employeeAssociationService).associateTeacher(employeeId, teacherId);

        // Act & Assert
        client.post().uri("/employees/{employeeId}/teachers/{teacherId}", employeeId, teacherId)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void disassociateTeacher_ShouldReturn204_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        doNothing().when(employeeAssociationService).disassociateTeacher(employeeId, teacherId);

        // Act & Assert
        client.delete().uri("/employees/{employeeId}/teachers/{teacherId}", employeeId, teacherId)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void associateStudent_ShouldReturn204_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        doNothing().when(employeeAssociationService).associateStudent(employeeId, studentId);

        // Act & Assert
        client.post().uri("/employees/{employeeId}/students/{studentId}", employeeId, studentId)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void disassociateStudent_ShouldReturn204_WhenIdsAreValid() {
        // Arrange
        UUID employeeId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();

        doNothing().when(employeeAssociationService).disassociateStudent(employeeId, studentId);

        // Act & Assert
        client.delete().uri("/employees/{employeeId}/students/{studentId}", employeeId, studentId)
                .exchange()
                .expectStatus().isNoContent();
    }
}
