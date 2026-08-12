package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UserMapper;
import com.wxrley.universityapi.dto.request.UserRequestDTO;
import com.wxrley.universityapi.dto.request.UserUpdateRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.exception.ConflictException;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testes unitários (Mockito) do {@link UserService}, com {@code UserRepository}, {@code PasswordEncoder} e
 * {@code UserMapper} mockados — exercitam apenas a lógica de negócio, sem contexto Spring nem banco.
 *
 * Cobrem o contrato {@code UserDetailsService} ({@code loadUserByUsername} resolvendo o usuário ou lançando
 * {@code UsernameNotFoundException}), o CRUD com validação de unicidade do username ({@code existsByUsername}/
 * {@code existsByUsernameAndIdNot} → {@code ValidationException}), a resolução por id via
 * {@code findById}-{@code orElseThrow} ({@code ResourceNotFoundException}) e o tratamento da senha no update —
 * reencode quando vem no payload, manutenção da senha atual quando vem {@code null}.
 *
 * Verificam também o invariante "≥1 admin": apoiados em {@code findByRoleWithLock},
 * {@code delete} e {@code update} recusam com {@code ConflictException} remover ou rebaixar o último ADMIN,
 * mas permitem a operação quando há outros admins.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    // Versão em que a entidade está no banco e o entity tag correspondente, o que o cliente leu no ETag.
    private static final long CURRENT_VERSION = 3L;
    private static final String CURRENT_ETAG = "\"3\"";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    @Test
    void loadUserByUsername_ShouldReturnUserDetails_WhenUsernameExists() {
        // Arrange
        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setPassword("$2a$encoded");
        entity.setRole(UserRole.USER);

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(entity));

        // Act
        var result = userService.loadUserByUsername("teacher1");

        // Assert
        assertNotNull(result);
        assertEquals("teacher1", result.getUsername());
    }

    @Test
    void loadUserByUsername_ShouldThrowUsernameNotFoundException_WhenUsernameDoesNotExist() {
        // Arrange
        when(userRepository.findByUsername("nonexistent")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(UsernameNotFoundException.class,
                () -> userService.loadUserByUsername("nonexistent"));
    }

    @Test
    void findAll_ShouldReturnPageResponseDTO() {
        // Arrange
        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setRole(UserRole.USER);

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        Page<User> page = new PageImpl<>(List.of(entity));

        when(userRepository.findAll(any(Pageable.class))).thenReturn(page);
        when(userMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        PageResponseDTO<UserResponseDTO> result = userService.findAll(PageRequest.of(0, 10));

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("teacher1", result.getContent().get(0).getUsername());
    }

    @Test
    void findById_ShouldReturnResponseDTO_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setRole(UserRole.USER);

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        UserResponseDTO result = userService.findById(id).body();

        // Assert
        assertNotNull(result);
        assertEquals(id, result.getId());
        assertEquals("teacher1", result.getUsername());
    }

    @Test
    void findById_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(userRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> userService.findById(id));

        assertTrue(exception.getMessage().contains(id.toString()));
    }

    @Test
    void create_ShouldReturnResponseDTO_WhenDataIsValid() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");
        requestDTO.setRole("USER");

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setRole(UserRole.USER);

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(entity.getId());
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.USER);

        when(userRepository.existsByUsername("teacher1")).thenReturn(false);
        when(passwordEncoder.encode("Str0ng@Passw0rd")).thenReturn("$2a$encoded");
        when(userRepository.save(any(User.class))).thenReturn(entity);
        when(userMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        UserResponseDTO result = userService.create(requestDTO).body();

        // Assert
        assertNotNull(result);
        assertEquals("teacher1", result.getUsername());
        assertEquals(UserRole.USER, result.getRole());
        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode("Str0ng@Passw0rd");
    }

    @Test
    void create_ShouldThrowValidationException_WhenUsernameIsDuplicated() {
        // Arrange
        UserRequestDTO requestDTO = new UserRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("Str0ng@Passw0rd");
        requestDTO.setRole("USER");

        when(userRepository.existsByUsername("teacher1")).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> userService.create(requestDTO));

        assertTrue(exception.getErrors().get(0).contains("Username already registered"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void update_ShouldReturnResponseDTO_WhenDataIsValidWithNewPassword() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setPassword("$2a$currentPasswordEncoded");
        entity.setRole(UserRole.USER);

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword("NewPassword@123");
        requestDTO.setRole("ADMIN");

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.ADMIN);

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.existsByUsernameAndIdNot("teacher1", id)).thenReturn(false);
        when(passwordEncoder.encode("NewPassword@123")).thenReturn("$2a$newPasswordEncoded");
        when(userRepository.save(entity)).thenReturn(entity);
        when(userMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        UserResponseDTO result = userService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals(UserRole.ADMIN, result.getRole());
        verify(passwordEncoder).encode("NewPassword@123");
        verify(userRepository).save(entity);
    }

    @Test
    void update_ShouldKeepCurrentPassword_WhenPasswordIsNull() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setPassword("$2a$currentPasswordEncoded");
        entity.setRole(UserRole.USER);

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setPassword(null);
        requestDTO.setRole("ADMIN");

        UserResponseDTO responseDTO = new UserResponseDTO();
        responseDTO.setId(id);
        responseDTO.setUsername("teacher1");
        responseDTO.setRole(UserRole.ADMIN);

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.existsByUsernameAndIdNot("teacher1", id)).thenReturn(false);
        when(userRepository.save(entity)).thenReturn(entity);
        when(userMapper.toResponseDTO(entity)).thenReturn(responseDTO);

        // Act
        UserResponseDTO result = userService.update(id, requestDTO, CURRENT_ETAG);

        // Assert
        assertNotNull(result);
        assertEquals(UserRole.ADMIN, result.getRole());
        assertEquals("$2a$currentPasswordEncoded", entity.getPassword());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void update_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("teacher1");
        requestDTO.setRole("USER");

        when(userRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> userService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrowValidationException_WhenUsernameBelongsToAnotherUser() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");
        entity.setRole(UserRole.USER);

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("admin");
        requestDTO.setRole("USER");

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.existsByUsernameAndIdNot("admin", id)).thenReturn(true);

        // Act & Assert
        ValidationException exception = assertThrows(ValidationException.class,
                () -> userService.update(id, requestDTO, CURRENT_ETAG));

        assertTrue(exception.getErrors().get(0).contains("Username already registered"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void delete_ShouldDeleteSuccessfully_WhenIdExists() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("teacher1");

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));

        // Act
        userService.delete(id, CURRENT_ETAG);

        // Assert
        verify(userRepository).delete(entity);
    }

    @Test
    void delete_ShouldThrowResourceNotFoundException_WhenIdDoesNotExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        when(userRepository.findById(id)).thenReturn(Optional.empty());

        // Act & Assert
        ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
                () -> userService.delete(id, CURRENT_ETAG));

        assertTrue(exception.getMessage().contains(id.toString()));
        verify(userRepository, never()).delete(any());
    }

    @Test
    void delete_ShouldThrowConflictException_WhenDeletingLastAdmin() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("admin");
        entity.setRole(UserRole.ADMIN);

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.findByRoleWithLock(UserRole.ADMIN)).thenReturn(List.of(entity));

        // Act & Assert
        assertThrows(ConflictException.class, () -> userService.delete(id, CURRENT_ETAG));
        verify(userRepository, never()).delete(any());
    }

    @Test
    void delete_ShouldDeleteAdmin_WhenOtherAdminsExist() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("admin");
        entity.setRole(UserRole.ADMIN);

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.findByRoleWithLock(UserRole.ADMIN)).thenReturn(List.of(entity, new User()));

        // Act
        userService.delete(id, CURRENT_ETAG);

        // Assert
        verify(userRepository).delete(entity);
    }

    @Test
    void update_ShouldThrowConflictException_WhenDemotingLastAdmin() {
        // Arrange
        UUID id = UUID.randomUUID();

        User entity = new User();
        ReflectionTestUtils.setField(entity, "id", id);
        ReflectionTestUtils.setField(entity, "version", CURRENT_VERSION);
        entity.setUsername("admin");
        entity.setRole(UserRole.ADMIN);

        UserUpdateRequestDTO requestDTO = new UserUpdateRequestDTO();
        requestDTO.setUsername("admin");
        requestDTO.setRole("USER");

        when(userRepository.findById(id)).thenReturn(Optional.of(entity));
        when(userRepository.existsByUsernameAndIdNot("admin", id)).thenReturn(false);
        when(userRepository.findByRoleWithLock(UserRole.ADMIN)).thenReturn(List.of(entity));

        // Act & Assert
        assertThrows(ConflictException.class, () -> userService.update(id, requestDTO, CURRENT_ETAG));
        verify(userRepository, never()).save(any());
    }
}
