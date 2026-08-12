package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.UniversityService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

/**
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link UniversityController}, com o {@code UniversityService}
 * mockado via {@code @MockitoBean} e {@code TestSecurityConfig} importada com os filtros desativados
 * ({@code addFilters = false}), de modo a exercitar apenas a lógica do controller (mapeamento de status
 * HTTP, validação {@code @Valid} e formato do JSON), nunca a autorização.
 *
 * Cobre o CRUD completo de universidades: listagem paginada e busca por id (200), criação (201),
 * atualização (200) e remoção (204). Verifica também a tradução das exceções de serviço em status HTTP —
 * {@code ResourceNotFoundException} em 404 no {@code findById}/{@code update}/{@code delete} —, o 400 da
 * Bean Validation quando {@code name} ou {@code acronym} vêm em branco ou {@code universityType} é nulo, e a
 * normalização do {@code acronym} para maiúsculas na desserialização do corpo.
 *
 * Cobre também os dois lados do {@code ETag}: a busca por id, o POST e o PUT emitem o header com a versão,
 * e o PUT/DELETE sem {@code If-Match} param no 428 sem sequer alcançar o service.
 *
 * O {@code @AutoConfigureMockMvc} permanece mesmo sem nenhum {@code MockMvc} injetado: é ele que publica
 * o bean ao qual o {@link RestTestClient} se liga — sem servidor no ar, o cliente resolve para
 * {@code bindTo(mockMvc)} — e é onde vive o {@code addFilters = false}. Removê-lo tiraria o slice do ar.
 */
@WebMvcTest(UniversityController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class UniversityControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private UniversityService universityService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        PageResponseDTO<UniversityResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(universityService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/universities")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].name").isEqualTo("University of Sao Paulo")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");

        when(universityService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isOk()
                // A versão sai no ETag, entre aspas: é este valor que a próxima escrita devolve no If-Match.
                .expectHeader().valueEquals(HttpHeaders.ETAG, ETAG)
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.name").isEqualTo("University of Sao Paulo")
                // O corpo continua o mesmo de sempre: a versão viaja no header, não como campo.
                .jsonPath("$.version").doesNotExist();
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(universityService.findById(id))
                .thenThrow(new ResourceNotFoundException("University with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/universities/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("University of Sao Paulo");
        responseDTO.setAcronym("USP");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        when(universityService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                // O 201 também traz o ETag, para editar o que se acabou de criar sem uma leitura no meio.
                .expectHeader().valueEquals(HttpHeaders.ETAG, ETAG)
                .expectBody()
                .jsonPath("$.name").isEqualTo("University of Sao Paulo")
                .jsonPath("$.acronym").isEqualTo("USP")
                .jsonPath("$.universityType").isEqualTo("PUBLIC");
    }

    @Test
    void create_ShouldUppercaseAcronym_WhenClientSendsLowercase() {
        // O @Uppercase do DTO é o que sustenta a unicidade case-insensitive da sigla — sem ele, "uc" e "UC"
        // entrariam como universidades distintas. O corpo vai como JSON cru para o valor que trafega ficar
        // à vista: é ele que a desserialização recebe, e é o resultado dela que o captor confere.
        String body = """
                {
                    "name": "University of California",
                    "acronym": "uc",
                    "universityType": "PUBLIC"
                }
                """;

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setName("University of California");
        responseDTO.setAcronym("UC");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        when(universityService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<UniversityRequestDTO> captor = ArgumentCaptor.forClass(UniversityRequestDTO.class);
        verify(universityService).create(captor.capture());
        assertEquals("UC", captor.getValue().getAcronym());
    }

    @Test
    void create_ShouldReturn400_WhenNameIsBlank() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenAcronymIsBlank() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("");
        requestDTO.setUniversityType("PUBLIC");

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenUniversityTypeIsNull() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType(null);

        // Act & Assert
        client.post().uri("/universities")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo - Updated");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        UniversityResponseDTO responseDTO = new UniversityResponseDTO();
        responseDTO.setId(id);
        responseDTO.setName("University of Sao Paulo - Updated");
        responseDTO.setAcronym("USP");
        responseDTO.setUniversityType(UniversityType.PUBLIC);

        when(universityService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/universities/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                // A resposta do PUT não traz ETag, e esta asserção é o que impede que ele volte: a RFC 9110
                // §9.3.4 só admite o validator quando o salvo é idêntico ao enviado, e aqui o corpo é
                // transformado (ver ETagUtils). Quem for reescrever relê o recurso e tira o ETag do GET.
                .expectHeader().doesNotExist(HttpHeaders.ETAG)
                .expectBody()
                .jsonPath("$.name").isEqualTo("University of Sao Paulo - Updated");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        when(universityService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("University with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/universities/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .body(requestDTO)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void update_ShouldReturn428_WhenIfMatchIsMissing() {
        // Arrange
        UniversityRequestDTO requestDTO = new UniversityRequestDTO();
        requestDTO.setName("University of Sao Paulo - Updated");
        requestDTO.setAcronym("USP");
        requestDTO.setUniversityType("PUBLIC");

        // Act & Assert
        client.put().uri("/universities/{id}", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.PRECONDITION_REQUIRED)
                .expectBody()
                .jsonPath("$.detail").value(String.class,
                        message -> assertThat(message, containsString("'If-Match'")));

        // Sem pré-condição a escrita nem chega ao service: é o que impede o last-write-wins de voltar
        // pela porta de quem simplesmente não manda o header.
        verify(universityService, never()).update(any(), any(), any());
    }

    @Test
    void delete_ShouldReturn204_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        doNothing().when(universityService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/universities/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("University with id " + id + " not found"))
                .when(universityService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/universities/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void delete_ShouldReturn428_WhenIfMatchIsMissing() {
        // Act & Assert
        client.delete().uri("/universities/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.PRECONDITION_REQUIRED);

        verify(universityService, never()).delete(any(), any());
    }
}
