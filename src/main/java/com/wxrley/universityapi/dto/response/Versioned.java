package com.wxrley.universityapi.dto.response;

/**
 * Par de um DTO de resposta com a versão da entidade que o originou, devolvido pelos serviços nas
 * operações de recurso único.
 *
 * Existe para levar a versão do {@code @Version} até o controller sem colocá-la no corpo: o controller
 * a emite no header {@code ETag} e ela volta no {@code If-Match} da próxima escrita, mantendo os
 * {@code *ResponseDTO} idênticos ao que a API sempre publicou. Um record em vez de um campo no DTO
 * porque a versão é metadado de transporte, não parte da representação do recurso — e assim não há como
 * ela vazar para o JSON por descuido.
 *
 * @param body o DTO que vai no corpo da resposta
 * @param version versão da entidade no momento da leitura ou da escrita
 * @param <T> tipo do DTO de resposta
 */
public record Versioned<T>(T body, long version) {

    /**
     * Devolve o entity tag correspondente a esta versão, já entre aspas.
     *
     * As aspas fazem parte do entity tag na RFC 9110, não são enfeite do header: um valor nu como
     * {@code 3} não é entity tag nenhum e o parser do {@code If-Match} não extrai nada dele. Devolver o
     * formato válido aqui evita que alguém compare o retorno deste método com um {@code If-Match} e nunca
     * case. Passá-lo ao {@code ResponseEntity.BodyBuilder.eTag} continua correto: o
     * {@code ETag.quoteETagIfNecessary} por trás dele não duplica aspas já presentes.
     *
     * @return a versão como entity tag, no formato do header {@code ETag}
     */
    public String etag() {
        return "\"" + version + "\"";
    }
}
