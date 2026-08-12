package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.config.TestSecurityConfig;
import com.wxrley.universityapi.dto.request.AuthLoginRequestDTO;
import com.wxrley.universityapi.dto.request.AuthRegisterRequestDTO;
import com.wxrley.universityapi.dto.response.AuthLoginResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.service.AuthService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes de slice MVC ({@code @WebMvcTest}) do {@link AuthController}, cobrindo {@code POST /auth/register}
 * e {@code POST /auth/login}, com {@code TestSecurityConfig} e os filtros desativados
 * ({@code addFilters = false}) para exercitar apenas a lógica do controller, não a autenticação; o
 * {@code AuthService} é mockado via {@code @MockitoBean}.
 *
 * Cenários do register: dado válido retorna 201 com o {@code UserResponseDTO} no corpo e o header
 * {@code Location} apontando para {@code /users/{id}} (não {@code /auth/register/{id}} — ver Javadoc do
 * {@link AuthController}); {@code username} em branco viola o {@code @NotBlank} e retorna 400; e um caso
 * confirma que o {@code username} chega ao service normalizado em minúsculas. Cenários do
 * login: login válido retorna 200 com {@code token} e {@code username} no corpo; {@code username} ou
 * {@code password} em branco viola o {@code @NotBlank} e retorna 400; e credenciais inválidas (serviço
 * lança {@code BadCredentialsException}) retornam 401.
 */
@WebMvcTest(AuthController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc(addFilters = false)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private RestTestClient client;

    @MockitoBean
    private AuthService authService;

    @Test
    void register_ShouldLowercaseUsername_WhenClientSendsMixedCase() {
        // O username é o campo mais sensível da normalização: além de único e case-sensitive no banco, ele é
        // o subject do JWT e a chave do throttle de login. Sem o @Lowercase, "John.Smith" viraria uma conta
        // separada de "john.smith", e quem digitasse a própria conta com outra caixa não entraria.
        String body = """
                {
                    "username": "John.Smith",
                    "password": "Str0ng@Passw0rd"
                }
                """;

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(UUID.randomUUID());
        responseDTO.setUsername("john.smith");
        responseDTO.setRole(UserRole.USER);

        when(authService.register(any())).thenReturn(new Versioned<>(responseDTO, 0L));

        // Act
        client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus().isCreated();

        // Assert — o que chegou ao service já veio normalizado
        ArgumentCaptor<AuthRegisterRequestDTO> captor = ArgumentCaptor.forClass(AuthRegisterRequestDTO.class);
        verify(authService).register(captor.capture());
        assertEquals("john.smith", captor.getValue().getUsername());
    }

    @Test
    void register_ShouldReturn201WithLocationAndBody_WhenDataIsValid() {
        // Arrange
        AuthRegisterRequestDTO requestDTO = new AuthRegisterRequestDTO();
        requestDTO.setUsername("newuser");
        requestDTO.setPassword("Str0ng@Passw0rd");

        UUID id = UUID.randomUUID();
        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("newuser");
        responseDTO.setRole(UserRole.USER);

        when(authService.register(any())).thenReturn(new Versioned<>(responseDTO, 0L));

        // Act & Assert
        client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isCreated()
                // /users/{id}, não /auth/register/{id}: o recurso criado não mora sob /auth. O prefixo
                // fica aberto porque a URL absoluta depende do host que serviu a requisição.
                .expectHeader().valueMatches("Location", ".*/users/" + id)
                .expectBody()
                .jsonPath("$.id").isEqualTo(id.toString())
                .jsonPath("$.username").isEqualTo("newuser")
                .jsonPath("$.role").isEqualTo("USER");
    }

    @Test
    void register_ShouldReturn400_WhenUsernameIsBlank() {
        // Arrange
        AuthRegisterRequestDTO requestDTO = new AuthRegisterRequestDTO();
        requestDTO.setUsername("");
        requestDTO.setPassword("Str0ng@Passw0rd");

        // Act & Assert
        client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void login_ShouldReturn200_WhenCredentialsAreValid() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");

        AuthLoginResponseDTO responseDTO = new AuthLoginResponseDTO("jwt-token-mock", "teacher1", UserRole.USER);

        when(authService.login(any())).thenReturn(responseDTO);

        // Act & Assert
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.token").isEqualTo("jwt-token-mock")
                .jsonPath("$.username").isEqualTo("teacher1");
    }

    @Test
    void login_ShouldReturn400_WhenUsernameIsBlank() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("");
        requestDTO.setPassword("Str0ng@Passw0rd");

        // Act & Assert
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void login_ShouldReturn400_WhenPasswordIsBlank() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("");

        // Act & Assert
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void login_ShouldReturn401_WhenCredentialsAreInvalid() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("WrongPass@123");

        when(authService.login(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        // Act & Assert
        client.post().uri("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestDTO)
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
