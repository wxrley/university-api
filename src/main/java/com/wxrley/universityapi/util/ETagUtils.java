package com.wxrley.universityapi.util;

import com.wxrley.universityapi.exception.PreconditionFailedException;
import com.wxrley.universityapi.exception.PreconditionRequiredException;
import com.wxrley.universityapi.model.BaseEntity;
import org.springframework.http.ETag;

/**
 * Utilitários da pré-condição {@code If-Match} compartilhados pelos controllers e services.
 *
 * O entity tag de um recurso é a versão do {@code @Version} herdado de BaseEntity: o controller a emite
 * no {@code ETag} da leitura e exige o {@code If-Match} na escrita ({@link #required}); o service, já
 * com a entidade carregada, confere se ela continua sendo a versão que o cliente leu
 * ({@link #requireMatch}). Fecha a janela humana — abrir a tela, alguém salvar, salvar por cima — que
 * o {@code @Version} sozinho não alcança, porque ele compara contra a versão que o próprio servidor
 * acabou de ler.
 *
 * A conferência acontece no service, e não pelo {@code checkNotModified} do Spring, porque o helper do
 * framework exige o entity tag em mãos antes de chamar o service — o que custaria uma segunda leitura da
 * entidade por requisição. Aqui ela é comparada de dentro da mesma transação que faz o UPDATE, com a
 * entidade que já foi carregada de qualquer forma.
 *
 * O {@code ETag} sai nas leituras de recurso único e nas criações, mas NÃO na resposta do PUT, e a ausência
 * é deliberada: a RFC 9110 §9.3.4 só admite um validator na resposta de um PUT quando o que foi salvo é
 * idêntico ao que veio na requisição, o que aqui nunca acontece — o corpo entra como {@code *RequestDTO} e
 * sai como {@code *ResponseDTO}, com id e timestamps acrescentados e os campos normalizados
 * ({@code @Uppercase}, {@code @Lowercase}, trim do StringTrimDeserializer). Devolver o entity tag ali
 * afirmaria que a cópia enviada pelo cliente é a versão corrente, e um {@code acronym} mandado em minúsculas
 * e gravado em maiúsculas já basta para isso ser falso. Quem vai escrever de novo relê o recurso e tira o
 * {@code ETag} do GET — o caminho que a própria §13.1.1 descreve. Nada disso enfraquece a pré-condição: o
 * {@code If-Match} segue obrigatório nas catorze escritas e o {@code @Version} segue restringindo o UPDATE.
 */
public final class ETagUtils {

    // Descrição única dos dois headers no OpenAPI: as 16 respostas que emitem o ETag e as 14 escritas que
    // cobram o If-Match dizem a mesma coisa, e uma constante é o que garante que continuem dizendo.
    public static final String ETAG_DESCRIPTION =
            "Current version of the resource, to be sent back in 'If-Match' on the next write";
    public static final String IF_MATCH_DESCRIPTION =
            "Entity tag of the version being modified, as returned in the 'ETag' header of a previous read or creation";

    private ETagUtils() {
    }

    /**
     * Exige o {@code If-Match} da requisição, devolvendo-o para o service conferir.
     *
     * O Spring não cobra o header por conta própria: sem {@code If-Match} a requisição seguiria em
     * frente e voltaria a ser last-write-wins. Recusá-la é o que transforma a proteção em garantia.
     *
     * Nos controllers o {@code @RequestHeader} fica {@code required = false} de propósito, e a
     * obrigatoriedade é declarada no {@code @Parameter} do OpenAPI: um header obrigatório para o Spring
     * faria o binding lançar MissingRequestHeaderException, que o handler de ServletRequestBindingException
     * converte em 400 — perdendo o 428, que é o status que a RFC 6585 reserva justamente para "esta API
     * exige requisição condicional".
     *
     * @param ifMatch o valor do header {@code If-Match}, ou {@code null} se ausente
     * @return o próprio {@code ifMatch}, garantidamente não nulo
     * @throws PreconditionRequiredException se o header estiver ausente ou em branco
     */
    public static String required(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PreconditionRequiredException(
                    "The 'If-Match' header is required for this operation. Send the ETag returned by a previous read of this resource.");
        }
        return ifMatch;
    }

    /**
     * Confere se a entidade ainda está na versão que o cliente declarou no {@code If-Match}.
     *
     * Delega o parsing e a comparação ao {@code ETag} do Spring, que implementa a gramática da RFC 9110:
     * aceita lista separada por vírgula, reconhece o coringa {@code *} (qualquer representação atual — a
     * existência do recurso já foi garantida pelo findById que precede esta chamada) e compara de forma
     * forte, como a RFC exige do {@code If-Match}, recusando um tag fraco {@code W/"..."}. Um valor sem
     * aspas não é entity tag válido: o parser não extrai tag nenhum e a pré-condição simplesmente não
     * casa.
     *
     * Não substitui o {@code @Version}: o UPDATE continua restrito por {@code version = ?}, então a
     * sobreposição de duas transações do servidor segue caindo em 409 depois desta conferência passar.
     *
     * @param entity a entidade carregada do banco, na versão atual
     * @param ifMatch o valor do header {@code If-Match} da requisição
     * @throws PreconditionFailedException se nenhum dos entity tags informados casar com a versão atual
     */
    public static void requireMatch(BaseEntity entity, String ifMatch) {
        ETag currentTag = new ETag(String.valueOf(entity.getVersion()), false);

        for (ETag requestedTag : ETag.parse(ifMatch)) {
            if (requestedTag.isWildcard() || requestedTag.compare(currentTag, true)) {
                return;
            }
        }

        throw new PreconditionFailedException(
                "The record was modified after the version sent in 'If-Match'. Reload the data and try again.");
    }
}
