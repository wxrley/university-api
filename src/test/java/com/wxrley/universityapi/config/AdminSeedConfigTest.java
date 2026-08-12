package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários (Mockito) do {@link AdminSeedConfig}, que exercitam o {@code CommandLineRunner} de seed do
 * admin produzido por {@code initData} com {@code UserRepository} e {@code PasswordEncoder} mockados.
 *
 * Cada cenário invoca o runner pelos helpers {@code runner()}/{@code runner(adminPassword)} (ou, para o caso
 * de normalização, chamando {@code initData} direto com um username de caixa mista) e verifica o contrato
 * de boot do seed: cria o admin (username/hash/role ADMIN, capturado por {@code ArgumentCaptor}) quando
 * ausente, normalizando o username para minúsculas antes de checar existência e salvar; não salva nada
 * quando já existe; engole a {@code DataIntegrityViolationException} quando a re-checagem confirma que
 * outra réplica criou o admin em boot concorrente (race condition benigna) e a relança quando o admin continua
 * ausente após a violação (erro de integridade real); e aborta o boot com {@code IllegalStateException}
 * quando o username vem em branco, quando a senha vem em branco e quando a senha não atende ao
 * {@code @StrongPassword}.
 */
@ExtendWith(MockitoExtension.class)
class AdminSeedConfigTest {

    private static final String ADMIN = "admin";
    private static final String PASSWORD = "Str0ng#TestPass";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private final AdminSeedConfig adminSeedConfig = new AdminSeedConfig();
    // Validator real (Hibernate Validator) para exercitar o guard @StrongPassword do seed.
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private CommandLineRunner runner() {
        return runner(PASSWORD);
    }

    private CommandLineRunner runner(String adminPassword) {
        return adminSeedConfig.initData(userRepository, passwordEncoder, validator, ADMIN, adminPassword);
    }

    @Test
    void initData_ShouldCreateAdmin_WhenItDoesNotExist() throws Exception {
        when(userRepository.existsByUsername(ADMIN)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");

        runner().run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(ADMIN, saved.getUsername());
        assertEquals("hash", saved.getPassword());
        assertEquals(UserRole.ADMIN, saved.getRole());
    }

    @Test
    void initData_ShouldNormalizeUsernameToLowercase_WhenConfiguredWithMixedCase() throws Exception {
        when(userRepository.existsByUsername(ADMIN)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");

        CommandLineRunner runner =
                adminSeedConfig.initData(userRepository, passwordEncoder, validator, "Admin", PASSWORD);
        runner.run();

        // existsByUsername precisa ser chamado já normalizado (ADMIN = "admin"), senão o mock acima
        // não teria casado e o Mockito acusaria interação não verificada / retorno default (false).
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(ADMIN, captor.getValue().getUsername());
    }

    @Test
    void initData_ShouldDoNothing_WhenAdminAlreadyExists() throws Exception {
        when(userRepository.existsByUsername(ADMIN)).thenReturn(true);

        runner().run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void initData_ShouldSwallowDuplicate_WhenConcurrentBootCreatedAdmin() throws Exception {
        // existsByUsername: false na checagem inicial, true na re-checagem após a violação
        when(userRepository.existsByUsername(ADMIN)).thenReturn(false, true);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(userRepository.save(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        // boot da replica perdedora segue limpo (race condition benigna)
        assertDoesNotThrow(() -> runner().run());
    }

    @Test
    void initData_ShouldRethrow_WhenIntegrityErrorIsNotTheConcurrentSeed() throws Exception {
        // admin continua ausente após a violação -> erro real de integridade, relança
        when(userRepository.existsByUsername(ADMIN)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(userRepository.save(any())).thenThrow(new DataIntegrityViolationException("real error"));

        assertThrows(DataIntegrityViolationException.class, () -> runner().run());
    }

    @Test
    void initData_ShouldAbortBoot_WhenUsernameIsBlank() {
        // ADMIN_USERNAME definida e vazia não cai no default 'admin' (o default só vale para a variável
        // ausente), e esse admin não conseguiria autenticar — o login exige @NotBlank e 3 caracteres.
        CommandLineRunner runner =
                adminSeedConfig.initData(userRepository, passwordEncoder, validator, "   ", PASSWORD);

        assertThrows(IllegalStateException.class, runner::run);
        verify(userRepository, never()).save(any());
    }

    @Test
    void initData_ShouldAbortBoot_WhenPasswordIsBlank() {
        // Senha em branco em qualquer perfil: admin sem senha não é aceito.
        assertThrows(IllegalStateException.class, () -> runner("   ").run());
        verify(userRepository, never()).save(any());
    }

    @Test
    void initData_ShouldAbortBoot_WhenPasswordIsWeak() {
        // Senha não-branca porém fraca (sem maiúscula nem dígito): a credencial admin não pode ficar
        // abaixo do @StrongPassword exigido dos usuários -> aborta o boot antes de tocar o repositório.
        assertThrows(IllegalStateException.class, () -> runner("weakpass").run());
        verify(userRepository, never()).save(any());
    }
}
