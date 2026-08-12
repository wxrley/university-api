package com.wxrley.universityapi.exception;

import java.io.Serial;

/**
 * Exceção lançada quando uma operação conflita com o estado atual do sistema —
 * uma regra de negócio que não pode ser violada, não um erro de input.
 * Convertida em HTTP 409 Conflict + ApiProblemDetail pelo GlobalExceptionHandler.
 *
 * Exemplo: rebaixar ou remover o último administrador (UserService).
 *
 * @see GlobalExceptionHandler#handleConflictException
 */
public class ConflictException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
