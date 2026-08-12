package com.wxrley.universityapi.exception;

import java.io.Serial;

/**
 * Exceção lançada quando uma escrita que exige pré-condição chega sem o header {@code If-Match}.
 * Convertida em HTTP 428 Precondition Required + ApiProblemDetail pelo GlobalExceptionHandler.
 *
 * Exigir o header — em vez de apenas honrá-lo quando presente — é o que torna a proteção contra lost
 * update uma garantia da API, e não uma cortesia ao cliente que se lembrar de mandá-lo.
 *
 * @see GlobalExceptionHandler#handlePreconditionRequired
 * @see com.wxrley.universityapi.util.ETagUtils#required
 */
public class PreconditionRequiredException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public PreconditionRequiredException(String message) {
        super(message);
    }
}
