package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.TeacherService;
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
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link TeacherController}, com o {@code TeacherService}
 * mockado via {@code @MockitoBean} e {@code TestSecurityConfig} (filtros desativados via
 * {@code addFilters = false}), de modo a exercitar apenas a lógica do controller, não a autorização.
 *
 * Verificam o mapeamento HTTP de cada endpoint: o status de sucesso (200 nas listagens e na busca por id,
 * 201 no {@code create}, 204 no {@code delete}), a tradução de {@code ResourceNotFoundException} em 404
 * ({@code findById}/{@code update}/{@code delete}) e a validação {@code @Valid} do {@code TeacherRequestDTO}
 * resultando em 400 (nome em branco, CPF mal formatado, e-mail inválido, {@code departmentId} nulo). Cobrem
 * ainda os endpoints específicos do Teacher — a listagem paginada por departamento
 * ({@code /by-department/{id}}) e a dos funcionários associados ({@code /{id}/employees}) —, conferindo o
 * envelope {@code PageResponseDTO} no JSON.
 */
@WebMvcTest(TeacherController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class TeacherControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private TeacherService teacherService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Roberto Oliveira");

        PageResponseDTO<TeacherResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(teacherService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/teachers")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Roberto Oliveira")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByDepartment_ShouldReturn200() {
        // Arrange
        UUID departmentId = UUID.randomUUID();

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Roberto Oliveira");

        PageResponseDTO<TeacherResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(teacherService.findByDepartment(eq(departmentId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/teachers/by-department/{departmentId}", departmentId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Roberto Oliveira")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Roberto Oliveira");

        when(teacherService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/teachers/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.name").isEqualTo("Roberto Oliveira");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(teacherService.findById(id))
                .thenThrow(new ResourceNotFoundException("Teacher with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/teachers/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldLowercaseInstitutionalEmail_WhenClientSendsMixedCase() {
        // O @Lowercase sustenta a unicidade case-sensitive do e-mail — e aqui ela é GLOBAL entre professores
        // e funcionários (constraint na tabela staff), então a falha vazaria para os dois domínios. O corpo vai
        // como JSON cru para o valor que trafega ficar à vista: é ele que a desserialização recebe.
        String body = """
                {
                    "name": "Roberto Oliveira",
                    "documentNumber": "11144477735",
                    "institutionalEmail": "Roberto.Oliveira@USP.BR",
                    "academicDegree": "DOCTORATE",
                    "workSchedule": "EXCLUSIVE_DEDICATION",
                    "departmentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
                }
                """;

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Roberto Oliveira");

        when(teacherService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<TeacherRequestDTO> captor = ArgumentCaptor.forClass(TeacherRequestDTO.class);
        verify(teacherService).create(captor.capture());
        assertEquals("roberto.oliveira@usp.br", captor.getValue().getInstitutionalEmail());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Roberto Oliveira");

        when(teacherService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Roberto Oliveira");
    }

    @Test
    void create_ShouldReturn400_WhenNameIsBlank() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenCpfFormatIsInvalid() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("123");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenEmailIsInvalid() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("invalid-email");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenDepartmentIdIsNull() {
        // Arrange
        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(null);

        // Act & Assert
        client.post().uri("/teachers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira - Updated");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("POSTDOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        TeacherResponseDTO responseDTO = new TeacherResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Roberto Oliveira - Updated");

        when(teacherService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/teachers/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Roberto Oliveira - Updated");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        TeacherRequestDTO requestDTO = new TeacherRequestDTO();
        requestDTO.setName("Roberto Oliveira");
        requestDTO.setDocumentNumber("11144477735");
        requestDTO.setInstitutionalEmail("roberto@usp.br");
        requestDTO.setAcademicDegree("DOCTORATE");
        requestDTO.setWorkSchedule("EXCLUSIVE_DEDICATION");
        requestDTO.setDepartmentId(UUID.randomUUID());

        when(teacherService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("Teacher with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/teachers/{id}", id)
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

        doNothing().when(teacherService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/teachers/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("Teacher with id " + id + " not found"))
                .when(teacherService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/teachers/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void findEmployeesByTeacher_ShouldReturn200() {
        // Arrange
        UUID teacherId = UUID.randomUUID();

        EmployeeResponseDTO responseDTO = new EmployeeResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Paulo Mendes");

        PageResponseDTO<EmployeeResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(teacherService.findEmployeesByTeacher(eq(teacherId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/teachers/{teacherId}/employees", teacherId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Paulo Mendes")
                .jsonPath("$.totalElements").isEqualTo(1);
    }
}
