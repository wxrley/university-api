package com.wxrley.universityapi.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste unitário puro (JUnit 5, sem contexto Spring nem mocks) do {@link LoginAttemptService}, o throttle de
 * login por username.
 *
 * Como o serviço não tem colaboradores, é instanciado diretamente via {@code new} num {@code @BeforeEach},
 * garantindo um cache Caffeine limpo por teste. Exercita a política de soft-lock — bloqueia só ao atingir o
 * limite de falhas (4 ainda liberam, a 5ª bloqueia), libera ao autenticar com sucesso e mantém a contagem
 * isolada por username (um usuário em soft-lock não afeta outro) — e o cálculo dos segundos restantes da
 * janela ({@code blockedForSeconds}, a base do header Retry-After do 429): zero sem falhas, dentro da faixa
 * da janela quando bloqueado.
 */
class LoginAttemptServiceTest {

    private LoginAttemptService loginAttemptService;

    @BeforeEach
    void setUp() {
        loginAttemptService = new LoginAttemptService();
    }

    @Test
    void isBlocked_ShouldReturnFalse_WhenNoFailures() {
        assertFalse(loginAttemptService.isBlocked("teacher1"));
    }

    @Test
    void isBlocked_ShouldReturnFalse_BelowMaxFailures() {
        for (int i = 0; i < 4; i++) {
            loginAttemptService.loginFailed("teacher1");
        }
        assertFalse(loginAttemptService.isBlocked("teacher1"));
    }

    @Test
    void isBlocked_ShouldReturnTrue_AfterMaxFailures() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("teacher1");
        }
        assertTrue(loginAttemptService.isBlocked("teacher1"));
    }

    @Test
    void loginSucceeded_ShouldResetFailures() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("teacher1");
        }
        loginAttemptService.loginSucceeded("teacher1");
        assertFalse(loginAttemptService.isBlocked("teacher1"));
    }

    @Test
    void failures_ShouldBeTrackedPerUsername() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("teacher1");
        }
        assertTrue(loginAttemptService.isBlocked("teacher1"));
        assertFalse(loginAttemptService.isBlocked("teacher2"));
    }

    @Test
    void blockedForSeconds_ShouldReturnZero_WhenNoFailures() {
        assertEquals(0L, loginAttemptService.blockedForSeconds("teacher1"));
    }

    @Test
    void blockedForSeconds_ShouldReturnRemainingWindow_WhenBlocked() {
        for (int i = 0; i < 5; i++) {
            loginAttemptService.loginFailed("teacher1");
        }

        // Logo após a última falha, o restante é a janela quase inteira (15 min = 900s);
        // o valor exato depende dos nanossegundos decorridos, então o assert é por faixa.
        long remaining = loginAttemptService.blockedForSeconds("teacher1");
        assertTrue(remaining > 0 && remaining <= 900,
                "expected remaining within (0, 900], got: " + remaining);
    }
}
