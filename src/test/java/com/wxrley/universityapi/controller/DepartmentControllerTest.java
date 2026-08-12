package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.DepartmentService;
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
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link DepartmentController}, com o {@code DepartmentService}
 * mockado via {@code @MockitoBean} e {@code TestSecurityConfig} importada com os filtros desativados
 * ({@code addFilters = false}), de modo a exercitar apenas a lógica do controller — mapeamento de status
 * HTTP, validação {@code @Valid} do corpo e formato do JSON —, não a autorização.
 *
 * Cobre o caminho feliz de cada endpoint (listar todos, listar por universidade, buscar por id, criar,
 * atualizar, deletar) e os de erro: 404 quando o serviço lança {@code ResourceNotFoundException} em
 * {@code findById}/{@code update}/{@code delete} e 400 da Bean Validation no {@code create} quando
 * {@code name} ou {@code acronym} vêm em branco ou {@code universityId} é nulo.
 */
@WebMvcTest(DepartmentController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class DepartmentControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private DepartmentService departmentService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Department of Computer Science");
        responseDTO.setAcronym("DCS");

        PageResponseDTO<DepartmentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(departmentService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/departments")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Department of Computer Science")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByUniversity_ShouldReturn200() {
        // Arrange
        UUID universityId = UUID.randomUUID();

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Department of Computer Science");

        PageResponseDTO<DepartmentResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(departmentService.findByUniversity(eq(universityId), any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/departments/by-university/{universityId}", universityId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("Department of Computer Science")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Department of Computer Science");
        responseDTO.setAcronym("DCS");

        when(departmentService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/departments/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.name").isEqualTo("Department of Computer Science");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(departmentService.findById(id))
                .thenThrow(new ResourceNotFoundException("Department with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/departments/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldNormalizeAcronymAndContactEmail_WhenClientSendsMixedCase() {
        // As duas anotações de caixa sustentam a unicidade case-sensitive do banco: sem elas, "cs"/"CS" e
        // e-mails com caixa distinta entrariam como departamentos diferentes. O corpo vai como JSON cru para
        // o valor que trafega ficar à vista: é ele que a desserialização recebe.
        String body = """
                {
                    "name": "Computer Science Department",
                    "acronym": "cs",
                    "contactEmail": "JOHN@University.EDU",
                    "universityId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
                }
                """;

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Computer Science Department");
        responseDTO.setAcronym("CS");

        when(departmentService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado nos dois campos
        ArgumentCaptor<DepartmentRequestDTO> captor = ArgumentCaptor.forClass(DepartmentRequestDTO.class);
        verify(departmentService).create(captor.capture());
        assertEquals("CS", captor.getValue().getAcronym());
        assertEquals("john@university.edu", captor.getValue().getContactEmail());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setContactEmail("dcs@usp.br");
        requestDTO.setUniversityId(UUID.randomUUID());

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("Department of Computer Science");
        responseDTO.setAcronym("DCS");

        when(departmentService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Department of Computer Science")
                .jsonPath("$.acronym").isEqualTo("DCS");
    }

    @Test
    void create_ShouldReturn400_WhenNameIsBlank() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenAcronymIsBlank() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("");
        requestDTO.setUniversityId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenUniversityIdIsNull() {
        // Arrange
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(null);

        // Act & Assert
        client.post().uri("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science - Updated");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("Department of Computer Science - Updated");
        responseDTO.setAcronym("DCS");

        when(departmentService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/departments/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Department of Computer Science - Updated");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Department of Computer Science");
        requestDTO.setAcronym("DCS");
        requestDTO.setUniversityId(UUID.randomUUID());

        when(departmentService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("Department with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/departments/{id}", id)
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

        doNothing().when(departmentService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/departments/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("Department with id " + id + " not found"))
                .when(departmentService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/departments/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }
}
