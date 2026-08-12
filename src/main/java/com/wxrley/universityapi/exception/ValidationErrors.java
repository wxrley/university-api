package com.wxrley.universityapi.exception;

import java.util.ArrayList;
import java.util.List;

/**
 * Acumulador fluente de erros de validação de unicidade pré-persistência, usado pelos métodos
 * {@code validateUniqueness}/{@code validateUniquenessForUpdate} dos services.
 *
 * Centraliza o esqueleto comum às validações dos services (lista local, {@code add} condicional e o
 * {@code throw} final só quando há erros): encadeie {@link #addIf} por campo e finalize com
 * {@link #throwIfAny}. A condição passada a {@code addIf} é avaliada normalmente pelo chamador (incluindo o
 * curto-circuito de {@code &&}), que controla assim o número de consultas {@code existsBy...} executadas.
 */
public final class ValidationErrors {

    private final List<String> errors = new ArrayList<>();

    /**
     * Registra {@code error} quando {@code condition} for verdadeira; caso contrário, não faz nada.
     *
     * @param condition resultado da checagem de unicidade do campo
     * @param error mensagem no formato {@code "field: message"}
     * @return este acumulador, para encadeamento
     */
    public ValidationErrors addIf(boolean condition, String error) {
        if (condition) {
            errors.add(error);
        }
        return this;
    }

    /**
     * Lança uma {@link ValidationException} com os erros acumulados, ou não faz nada se não houver nenhum.
     *
     * @throws ValidationException se ao menos um erro foi registrado
     */
    public void throwIfAny() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
