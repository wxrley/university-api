package com.wxrley.universityapi.exception;

import java.io.Serial;

/**
 * Exceção lançada quando um recurso de domínio não é encontrado por ID
 * ou quando uma FK referencia registro inexistente.
 * Convertida em HTTP 404 + ApiProblemDetail pelo GlobalExceptionHandler.
 *
 * Distinta de NoResourceFoundException do Spring, que indica rota HTTP inexistente.
 *
 * @see GlobalExceptionHandler#handleResourceNotFoundException
 */
public class ResourceNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param message mensagem de erro, normalmente no formato {@code "<Resource> with id <id> not found"}
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }

    /**
     * Cria a exceção com a mensagem padrão {@code "<resource> with id <id> not found"}. Factory para o caso
     * dominante (recurso ausente por id), evitando repetir a concatenação em cada service.
     *
     * @param resource nome do recurso em inglês (ex.: {@code "University"})
     * @param id identificador procurado
     * @return a exceção pronta para lançar
     */
    public static ResourceNotFoundException of(String resource, Object id) {
        return new ResourceNotFoundException(resource + " with id " + id + " not found");
    }
}
