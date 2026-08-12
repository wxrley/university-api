package com.wxrley.universityapi.exception;

import java.io.Serial;

/**
 * Exceção lançada quando o {@code If-Match} da requisição aponta para uma versão que não é mais a
 * atual — outra requisição alterou o registro entre a leitura do cliente e esta escrita.
 * Convertida em HTTP 412 Precondition Failed + ApiProblemDetail pelo GlobalExceptionHandler.
 *
 * Não se confunde com o 409 de ObjectOptimisticLockingFailureException, embora os dois nasçam do mesmo
 * {@code @Version}: aqui a versão do cliente já estava defasada no momento da conferência (a janela
 * humana, de minutos); lá ela envelheceu entre a conferência e o UPDATE, na janela de milissegundos em
 * que duas transações do servidor se sobrepõem.
 *
 * @see GlobalExceptionHandler#handlePreconditionFailed
 * @see com.wxrley.universityapi.util.ETagUtils#requireMatch
 */
public class PreconditionFailedException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public PreconditionFailedException(String message) {
        super(message);
    }
}
