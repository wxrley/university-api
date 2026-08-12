package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentCardResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.StudentCardService;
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

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link StudentCardController}, com o {@code StudentCardService}
 * mockado e os filtros de segurança desativados (via {@code TestSecurityConfig} e {@code addFilters = false}),
 * de modo a exercitar apenas a lógica do controller — mapeamento de status HTTP, validação {@code @Valid} do
 * corpo e formato do JSON —, sem passar pela autenticação.
 *
 * Cobre os seis endpoints REST: listagem paginada, busca por id (200/404) e busca pelo aluno dono
 * (200/404, tanto aluno inexistente quanto aluno sem carteira), criação (201, mais 400 quando
 * {@code cardNumber} vem em branco, {@code studentId} é nulo ou a validade não é posterior à emissão),
 * atualização (200/404) e remoção (204/404). Um caso confirma que o {@code cardNumber} chega ao service
 * normalizado em maiúsculas.
 * Inclui um caso de regressão: após a remoção de {@code @FutureOrPresent} de {@code expiryDate}, o update de
 * uma carteira já vencida (validade no passado) deve retornar 200 em vez de 400.
 */
@WebMvcTest(StudentCardController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class StudentCardControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private StudentCardService studentCardService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setCardNumber("CARD-USP-001");

        PageResponseDTO<StudentCardResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(studentCardService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/student-cards")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].cardNumber").isEqualTo("CARD-USP-001")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findByStudent_ShouldReturn200_WhenStudentHasCard() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentCardService.findByStudent(studentId)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/student-cards/by-student/{studentId}", studentId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cardNumber").isEqualTo("CARD-USP-001");
    }

    @Test
    void findByStudent_ShouldReturn404_WhenStudentDoesNotExist() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        when(studentCardService.findByStudent(studentId))
                .thenThrow(new ResourceNotFoundException("Student with id " + studentId + " not found"));

        // Act & Assert
        client.get().uri("/student-cards/by-student/{studentId}", studentId)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void findByStudent_ShouldReturn404_WhenStudentHasNoCard() {
        // Arrange
        UUID studentId = UUID.randomUUID();

        when(studentCardService.findByStudent(studentId))
                .thenThrow(new ResourceNotFoundException("Student card with student id " + studentId + " not found"));

        // Act & Assert
        client.get().uri("/student-cards/by-student/{studentId}", studentId)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(id);
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentCardService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/student-cards/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.cardNumber").isEqualTo("CARD-USP-001");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(studentCardService.findById(id))
                .thenThrow(new ResourceNotFoundException("Student card with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/student-cards/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldUppercaseCardNumber_WhenClientSendsLowercase() {
        // O número da carteira é único e case-sensitive no banco, e seu formato tem letras — sem o
        // @Uppercase, "stu-2024-0001" e "STU-2024-0001" entrariam como carteiras distintas. O corpo vai como
        // JSON cru para o valor que trafega ficar à vista: é ele que a desserialização recebe.
        String body = """
                {
                    "cardNumber": "stu-2024-0001",
                    "issueDate": "2024-03-01",
                    "expiryDate": "2028-03-01",
                    "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
                }
                """;

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setCardNumber("STU-2024-0001");

        when(studentCardService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<StudentCardRequestDTO> captor = ArgumentCaptor.forClass(StudentCardRequestDTO.class);
        verify(studentCardService).create(captor.capture());
        assertEquals("STU-2024-0001", captor.getValue().getCardNumber());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2028, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setCardNumber("CARD-USP-001");

        when(studentCardService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.cardNumber").isEqualTo("CARD-USP-001");
    }

    @Test
    void create_ShouldReturn400_WhenCardNumberIsBlank() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2028, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenStudentIdIsNull() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2028, 3, 1));
        requestDTO.setStudentId(null);

        // Act & Assert
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    // Regra de datas (constraint de classe @ExpiryAfterIssueDate): validade não-posterior à emissão é
    // rejeitada pelo @Valid antes de chegar ao serviço, com o erro preso ao campo expiryDate.
    @Test
    void create_ShouldReturn400_WhenExpiryDateEqualsIssueDate() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-010");
        requestDTO.setIssueDate(LocalDate.of(2025, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2025, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest()
                // Corpo inteiro, e não um campo do ApiProblemDetail: a mensagem vem de uma constraint de classe,
                // então o teste não se prende a onde o handler a acomoda dentro do envelope.
                .expectBody(String.class)
                .value(body -> assertThat(body, containsString("Expiry date must be after the issue date")));
    }

    @Test
    void create_ShouldReturn400_WhenExpiryDateBeforeIssueDate() {
        // Arrange
        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-011");
        requestDTO.setIssueDate(LocalDate.of(2025, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2025, 2, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        // Act & Assert
        client.post().uri("/student-cards")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(String.class)
                .value(body -> assertThat(body, containsString("Expiry date must be after the issue date")));
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001-UPDATED");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2029, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(id);
        responseDTO.setCardNumber("CARD-USP-001-UPDATED");

        when(studentCardService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/student-cards/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cardNumber").isEqualTo("CARD-USP-001-UPDATED");
    }

    // Regressão: após remover @FutureOrPresent de expiryDate, uma carteira vencida (validade no
    // passado) deve poder ser atualizada — antes, o próprio valor existente era rejeitado com 400.
    @Test
    void update_ShouldReturn200_WhenCardIsAlreadyExpired() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-OLD");
        requestDTO.setIssueDate(LocalDate.of(2019, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2020, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        StudentCardResponseDTO responseDTO = new StudentCardResponseDTO();
        responseDTO.setId(id);
        responseDTO.setCardNumber("CARD-USP-OLD");

        when(studentCardService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/student-cards/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cardNumber").isEqualTo("CARD-USP-OLD");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        StudentCardRequestDTO requestDTO = new StudentCardRequestDTO();
        requestDTO.setCardNumber("CARD-USP-001");
        requestDTO.setIssueDate(LocalDate.of(2024, 3, 1));
        requestDTO.setExpiryDate(LocalDate.of(2028, 3, 1));
        requestDTO.setStudentId(UUID.randomUUID());

        when(studentCardService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("Student card with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/student-cards/{id}", id)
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

        doNothing().when(studentCardService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/student-cards/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("Student card with id " + id + " not found"))
                .when(studentCardService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/student-cards/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }
}
