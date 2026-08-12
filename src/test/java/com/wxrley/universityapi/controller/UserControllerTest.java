package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.UserRequestDTO;
import com.wxrley.universityapi.dto.request.UserUpdateRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.service.UserService;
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
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link UserController}, com o {@code UserService} mockado via
 * {@code @MockitoBean} e {@code TestSecurityConfig} importada com os filtros desativados
 * ({@code addFilters = false}), de modo que os cenários exercitam apenas a lógica do controller: mapeamento
 * de status HTTP, validação {@code @Valid} do corpo e formato do JSON.
 *
 * Cobre, por endpoint: {@code GET /users} retornando 200 com o envelope paginado
 * ({@code content}/{@code totalElements}); {@code GET /users/{id}} 200 quando existe e 404 quando o serviço
 * lança {@code ResourceNotFoundException}; {@code POST /users} 201 com dados válidos e 400 para cada falha de
 * Bean Validation (username em branco, senha curta, role nula), mais um caso confirmando que o
 * {@code username} chega ao service normalizado em minúsculas; {@code PUT /users/{id}} 200 e 404; e
 * {@code DELETE /users/{id}} 204 e 404.
 */
@WebMvcTest(UserController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class UserControllerTest {

    // Versão devolvida pelo service mockado e o entity tag correspondente, entre aspas como manda a RFC 9110.
    private static final long VERSION = 4L;
    private static final String ETAG = "\"4\"";

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private UserService userService;

    @Test
    void findAll_ShouldReturn200() {
        // Arrange
        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        PageResponseDTO<UserResponseDTO> pageResponse = new PageResponseDTO<>(
                List.of(responseDTO), 0, 10, 1, 1, true, true
        );

        when(userService.findAll(any())).thenReturn(pageResponse);

        // Act & Assert
        client.get().uri("/users")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].username").isEqualTo("teacher1")
                .jsonPath("$.totalElements").isEqualTo(1);
    }

    @Test
    void findById_ShouldReturn200_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        when(userService.findById(id)).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.get().uri("/users/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.username").isEqualTo("teacher1");
    }

    @Test
    void findById_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(userService.findById(id))
                .thenThrow(new ResourceNotFoundException("User with id " + id + " not found"));

        // Act & Assert
        client.get().uri("/users/{id}", id)
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void create_ShouldLowercaseUsername_WhenClientSendsMixedCase() {
        // Caminho administrativo de criação — o par do /auth/register. O username é único e case-sensitive no
        // banco, e ainda é o subject do JWT e a chave do throttle de login.
        String body = """
                {
                    "username": "Teacher1",
                    "password": "Str0ng@Passw0rd",
                    "role": "USER"
                }
                """;

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        when(userService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act
        client.post().uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<UserRequestDTO> captor = ArgumentCaptor.forClass(UserRequestDTO.class);
        verify(userService).create(captor.capture());
        assertEquals("teacher1", captor.getValue().getUsername());
    }

    @Test
    void create_ShouldReturn201_WhenDataIsValid() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");
        requestDTO.setRole("USER");

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        when(userService.create(any())).thenReturn(new Versioned<>(responseDTO, VERSION));

        // Act & Assert
        client.post().uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.username").isEqualTo("teacher1")
                .jsonPath("$.role").isEqualTo("USER");
    }

    @Test
    void create_ShouldReturn400_WhenUsernameIsBlank() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("");
        requestDTO.setPassword("Str0ng@Passw0rd");
        requestDTO.setRole("USER");

        // Act & Assert
        client.post().uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenPasswordIsTooShort() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("123");
        requestDTO.setRole("USER");

        // Act & Assert
        client.post().uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void create_ShouldReturn400_WhenRoleIsNull() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");
        requestDTO.setRole(null);

        // Act & Assert
        client.post().uri("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void update_ShouldReturn200_WhenDataIsValid() {
        // Arrange
        UUID id = UUID.randomUUID();

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setRole("ADMIN");

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.ADMIN);

        when(userService.update(eq(id), any(), eq(ETAG))).thenReturn(responseDTO);

        // Act & Assert
        client.put().uri("/users/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.role").isEqualTo("ADMIN");
    }

    @Test
    void update_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setRole("USER");

        when(userService.update(eq(id), any(), eq(ETAG)))
                .thenThrow(new ResourceNotFoundException("User with id " + id + " not found"));

        // Act & Assert
        client.put().uri("/users/{id}", id)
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

        doNothing().when(userService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/users/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void delete_ShouldReturn404_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        doThrow(new ResourceNotFoundException("User with id " + id + " not found"))
                .when(userService).delete(id, ETAG);

        // Act & Assert
        client.delete().uri("/users/{id}", id)
                .header(HttpHeaders.IF_MATCH, ETAG)
                .exchange()
                .expectStatus().isNotFound();
    }
}
