package com.wxrley.universityapi.exception;

import java.io.Serial;

/**
 * Exceção lançada quando uma conta está temporariamente bloqueada por excesso de
 * tentativas de login — o soft-lock anti-brute-force do LoginAttemptService.
 * Convertida em HTTP 429 Too Many Requests + ApiProblemDetail pelo GlobalExceptionHandler.
 *
 * @see GlobalExceptionHandler#handleTooManyRequests
 * @see com.wxrley.universityapi.security.LoginAttemptService
 */
public class TooManyRequestsException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    // Segundos restantes do soft-lock, emitidos no header Retry-After do 429; 0 = desconhecido (sem header).
    private final long retryAfterSeconds;

    public TooManyRequestsException(String message) {
        this(message, 0);
    }

    /**
     * @param message mensagem de erro
     * @param retryAfterSeconds segundos restantes do soft-lock, ou 0 se desconhecido
     */
    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
