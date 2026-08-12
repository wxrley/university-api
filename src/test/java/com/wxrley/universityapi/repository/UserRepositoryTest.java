package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.config.DataJpaTestWithAuditing;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Slice de persistência ({@code @DataJpaTestWithAuditing}, em H2) dos derived finders do {@link UserRepository}.
 *
 * Cada teste parte de um único {@code User} ("teacher1", role USER) recriado no {@code setUp} após um
 * {@code deleteAll}, e verifica os finders que sustentam a autenticação e a validação de unicidade do
 * {@code UserService}: {@code findByUsername} (presente e ausente), {@code existsByUsername} e
 * {@code existsByUsernameAndIdNot}. Os dois casos desta última cobrem a exclusão do próprio registro no
 * update: false quando o username pertence ao mesmo id consultado, true quando pertence a outro.
 */
@DataJpaTestWithAuditing
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User savedUser;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();

        User user = new User();
        user.setUsername("teacher1");
        user.setPassword("$2a$encoded");
        user.setRole(UserRole.USER);
        savedUser = userRepository.save(user);
    }

    @Test
    void findByUsername_ShouldReturnUser_WhenUsernameExists() {
        // Act
        Optional<User> result = userRepository.findByUsername("teacher1");

        // Assert
        assertTrue(result.isPresent());
        assertEquals("teacher1", result.get().getUsername());
    }

    @Test
    void findByUsername_ShouldReturnEmpty_WhenUsernameDoesNotExist() {
        // Act
        Optional<User> result = userRepository.findByUsername("nonexistent");

        // Assert
        assertTrue(result.isEmpty());
    }

    @Test
    void existsByUsername_ShouldReturnTrue_WhenUsernameExists() {
        // Act & Assert
        assertTrue(userRepository.existsByUsername("teacher1"));
    }

    @Test
    void existsByUsername_ShouldReturnFalse_WhenUsernameDoesNotExist() {
        // Act & Assert
        assertFalse(userRepository.existsByUsername("coordinator1"));
    }

    @Test
    void existsByUsernameAndIdNot_ShouldReturnFalse_WhenUsernameBelongsToSameRecord() {
        // Act & Assert
        assertFalse(userRepository.existsByUsernameAndIdNot("teacher1", savedUser.getId()));
    }

    @Test
    void existsByUsernameAndIdNot_ShouldReturnTrue_WhenUsernameBelongsToAnotherRecord() {
        // Arrange
        User another = new User();
        another.setUsername("coordinator1");
        another.setPassword("$2a$encoded");
        another.setRole(UserRole.ADMIN);
        User savedAnother = userRepository.save(another);

        // Act & Assert
        assertTrue(userRepository.existsByUsernameAndIdNot("teacher1", savedAnother.getId()));
    }
}
