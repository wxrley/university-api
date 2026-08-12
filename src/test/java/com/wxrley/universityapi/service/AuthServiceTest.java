package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UserMapper;
import com.wxrley.universityapi.dto.request.AuthLoginRequestDTO;
import com.wxrley.universityapi.dto.request.AuthRegisterRequestDTO;
import com.wxrley.universityapi.dto.response.AuthLoginResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.exception.TooManyRequestsException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import com.wxrley.universityapi.security.LoginAttemptService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito) de {@link AuthService}, com {@code UserRepository}, {@code PasswordEncoder},
 * {@code JwtUtil}, {@code AuthenticationManager}, {@code LoginAttemptService} e {@code UserMapper} mockados.
 *
 * No login: no caminho feliz, autentica via {@code AuthenticationManager}, reusa a entidade {@code User} do
 * principal para gerar o token e zera o contador de falhas ({@code loginSucceeded}); numa credencial
 * inválida, propaga {@code BadCredentialsException} (rumo ao 401) e registra a falha ({@code loginFailed})
 * sem consultar o repositório; e numa conta em soft-lock, recusa com {@code TooManyRequestsException} —
 * carregando os segundos restantes do bloqueio, que viram o header Retry-After — antes mesmo de tentar
 * autenticar.
 *
 * No register: username livre cria o usuário com papel USER (senha em hash, capturada por
 * {@code ArgumentCaptor}) e devolve o {@code UserResponseDTO} mapeado; username já cadastrado lança
 * {@code ValidationException} sem chamar {@code save}.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_ShouldReturnTokenAndUserData_WhenCredentialsAreValid() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");

        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setUsername("teacher1");
        user.setRole(UserRole.USER);

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(user);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtUtil.generateToken(eq(user), anyInt(), eq(user.getId()))).thenReturn("jwt-token-mock");

        // Act
        AuthLoginResponseDTO result = authService.login(requestDTO);

        // Assert
        assertNotNull(result);
        assertEquals("jwt-token-mock", result.getToken());
        assertEquals("teacher1", result.getUsername());
        assertEquals(UserRole.USER, result.getRole());
        verify(loginAttemptService).loginSucceeded("teacher1");
    }

    @Test
    void login_ShouldThrowBadCredentialsException_WhenPasswordIsIncorrect() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("WrongPass@123");

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        // Act & Assert
        assertThrows(BadCredentialsException.class,
                () -> authService.login(requestDTO));

        verify(userRepository, never()).findByUsername(any());
        verify(loginAttemptService).loginFailed("teacher1");
    }

    @Test
    void login_ShouldThrowTooManyRequestsException_WhenAccountIsBlocked() {
        // Arrange
        AuthLoginRequestDTO requestDTO = new AuthLoginRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");

        when(loginAttemptService.isBlocked("teacher1")).thenReturn(true);
        when(loginAttemptService.blockedForSeconds("teacher1")).thenReturn(300L);

        // Act & Assert
        TooManyRequestsException exception = assertThrows(TooManyRequestsException.class,
                () -> authService.login(requestDTO));

        // Os segundos restantes do soft-lock viajam na exceção e viram o header Retry-After do 429.
        assertEquals(300L, exception.getRetryAfterSeconds());
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    void register_ShouldReturnUserResponseDTO_WhenUsernameIsAvailable() {
        // Arrange
        AuthRegisterRequestDTO requestDTO = new AuthRegisterRequestDTO();
        requestDTO.setUsername("newuser");
        requestDTO.setPassword("Str0ng@Passw0rd");

        User savedUser = new User();
        ReflectionTestUtils.setField(savedUser, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(savedUser, "version", 0L);
        savedUser.setUsername("newuser");
        savedUser.setRole(UserRole.USER);

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(savedUser.getId());
        responseDTO.setUsername("newuser");
        responseDTO.setRole(UserRole.USER);

        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(passwordEncoder.encode("Str0ng@Passw0rd")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(userMapper.toResponseDTO(savedUser)).thenReturn(responseDTO);

        // Act
        UserResponseDTO result = authService.register(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("newuser", result.getUsername());
        assertEquals(UserRole.USER, result.getRole());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(UserRole.USER, captor.getValue().getRole());
        assertEquals("hash", captor.getValue().getPassword());
    }

    @Test
    void register_ShouldThrowValidationException_WhenUsernameAlreadyExists() {
        // Arrange
        AuthRegisterRequestDTO requestDTO = new AuthRegisterRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");

        when(userRepository.existsByUsername("teacher1")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> authService.register(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Username already registered"));
        verify(userRepository, never()).save(any());
    }
}
