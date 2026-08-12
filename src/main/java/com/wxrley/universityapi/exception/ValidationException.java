package com.wxrley.universityapi.exception;

import java.io.Serial;
import java.util.List;

/**
 * Exceção de validação de regra de negócio pré-persistência lançada pelos Services — a unicidade
 * (validateUniqueness/validateUniquenessForUpdate) é o caso dominante, mas cobre qualquer checagem pontual
 * que dependa de dado já resolvido do banco (ex.: StudentCardService validando issueDate contra o
 * birthDate do aluno). Acumula múltiplos erros num único throw quando aplicável.
 *
 * Convertida em HTTP 400 + ApiProblemDetail com lista de erros pelo GlobalExceptionHandler.
 *
 * @see GlobalExceptionHandler#handleValidationException
 */
public class ValidationException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final List<String> errors;

    /**
     * @param errors lista de mensagens de erro acumuladas, formato {@code "field: message"}
     */
    public ValidationException(List<String> errors) {
        super("Validation error");
        this.errors = errors;
    }

    public List<String> getErrors() {
        return errors;
    }
}
