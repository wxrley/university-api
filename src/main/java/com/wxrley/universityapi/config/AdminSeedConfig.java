package com.wxrley.universityapi.config;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.validation.StrongPassword;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cria o usuário admin no primeiro boot da aplicação se ele ainda não existir.
 *
 * Implementado como {@link CommandLineRunner} produzido por {@code @Bean} —
 * roda após o context estar pronto e antes da aplicação aceitar requests. A
 * operação é idempotente ({@code existsByUsername} antes de salvar): em boots
 * subsequentes sobre um schema que persiste os dados (perfis {@code container}/
 * produção, com {@code ddl-auto=validate} + Flyway), o admin não é recriado
 * nem sobrescrito. Sob boot concorrente de réplicas (primeiro deploy,
 * banco vazio), o check-then-act é arbitrado pela constraint unique de
 * {@code username}: a réplica perdedora captura a
 * {@code DataIntegrityViolationException}, confirma que o admin já existe e
 * segue, sem quebrar o startup.
 *
 * Credenciais lidas via {@code app.admin.username} (default {@code admin}) e
 * {@code app.admin.password}. A senha não tem default em nenhum perfil: {@code ADMIN_PASSWORD} é
 * obrigatória, mesmo contrato de {@code DB_PASSWORD}/{@code JWT_SECRET} — ausente, o placeholder não
 * resolve e o boot falha; em branco, o guard abaixo aborta. Assim não há credencial admin pública
 * embutida no repositório. O username tem o mesmo guard de branco porque o default {@code admin} só
 * cobre a variável ausente: definida e vazia, ela resolve para string vazia.
 *
 * A força da senha é validada no boot: embora o admin seja criado direto via {@code new User()} (sem
 * passar por {@code UserRequestDTO}), a {@code ADMIN_PASSWORD} é checada contra a mesma regra
 * {@code @StrongPassword} dos usuários via {@code Validator.validateValue} — uma senha fraca aborta o
 * boot. Assim a credencial mais privilegiada do sistema não fica abaixo do padrão exigido das demais.
 *
 * Pelo mesmo motivo, o {@code username} também é normalizado para minúsculas aqui manualmente: o
 * {@code @Lowercase} dos {@code RequestDTO} de usuário só age na desserialização Jackson, que este
 * caminho (uma property, não um corpo JSON) não atravessa.
 */
@Configuration
public class AdminSeedConfig {

    private static final Logger log = LoggerFactory.getLogger(AdminSeedConfig.class);

    @Bean
    public CommandLineRunner initData(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Validator validator,
            @Value("${app.admin.username}") String rawAdminUsername,
            @Value("${app.admin.password}") String adminPassword) {
        return args -> {
            // Username em branco nunca é aceito: o default do placeholder só vale para a variável ausente,
            // então ADMIN_USERNAME definida e vazia chega aqui como string vazia — e o admin criado assim
            // não conseguiria autenticar, porque o login exige @NotBlank e no mínimo 3 caracteres.
            if (rawAdminUsername == null || rawAdminUsername.isBlank()) {
                throw new IllegalStateException(
                        "Admin username is not configured. Set the ADMIN_USERNAME environment variable.");
            }

            // Senha em branco nunca é aceita (qualquer perfil): seria um admin sem senha.
            if (adminPassword == null || adminPassword.isBlank()) {
                throw new IllegalStateException(
                        "Admin password is not configured. Set the ADMIN_PASSWORD environment variable.");
            }

            // Reaproveita a regra @StrongPassword (a mesma exigida dos usuários) na credencial mais
            // privilegiada do sistema, via Validator.validateValue — sem reinlinar @Size/@Pattern. Senha
            // fraca aborta o boot com mensagem clara, mesmo contrato fail-fast da senha em branco acima.
            Set<ConstraintViolation<PasswordHolder>> violations =
                    validator.validateValue(PasswordHolder.class, "password", adminPassword);
            if (!violations.isEmpty()) {
                String reasons = violations.stream()
                        .map(ConstraintViolation::getMessage)
                        .collect(Collectors.joining("; "));
                throw new IllegalStateException(
                        "Admin password does not meet the strength requirements: " + reasons);
            }

            // Locale.ROOT: normalização de identificador, não de texto de exibição — evita depender da
            // localidade padrão da JVM (ex.: o 'i' turco). Mesmo racional do LowercaseStringDeserializer.
            String adminUsername = rawAdminUsername.toLowerCase(Locale.ROOT);

            if (!userRepository.existsByUsername(adminUsername)) {
                User admin = new User();
                admin.setUsername(adminUsername);
                admin.setPassword(passwordEncoder.encode(adminPassword));
                admin.setRole(UserRole.ADMIN);

                try {
                    userRepository.save(admin);
                    log.info("Admin user '{}' created by the initial seed", adminUsername);
                } catch (DataIntegrityViolationException e) {
                    // Boot concorrente de réplicas: outra instância criou o admin entre o
                    // existsByUsername e o save. Se o admin de fato já existe, a race condition
                    // é benigna e o boot segue; senão, é erro de integridade real — relança.
                    if (userRepository.existsByUsername(adminUsername)) {
                        log.info("Admin user '{}' already existed (created by another instance during concurrent boot); continuing", adminUsername);
                    } else {
                        throw e;
                    }
                }
            }
        };
    }

    // Tipo mínimo que carrega um campo @StrongPassword, só para reaproveitar a regra via
    // Validator.validateValue, sem reinlinar @Size/@Pattern — a força de senha mora num só lugar.
    private static final class PasswordHolder {
        @StrongPassword
        private String password;
    }
}
