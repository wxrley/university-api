package com.wxrley.universityapi.util;

import com.wxrley.universityapi.exception.PreconditionFailedException;
import com.wxrley.universityapi.exception.PreconditionRequiredException;
import com.wxrley.universityapi.model.University;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Testes unitários do {@link ETagUtils}, onde vive a semântica da pré-condição {@code If-Match} que os sete
 * domínios compartilham — exercitá-la uma vez aqui evita repetir os mesmos casos em cada service.
 *
 * Cobre as duas pontas: {@code required}, que recusa a escrita sem o header (428), e {@code requireMatch},
 * que compara o entity tag do cliente com a versão atual da entidade. Nesta segunda, o que está sob teste é
 * a aderência à RFC 9110 — comparação forte (um tag fraco {@code W/"..."} não casa), coringa {@code *}
 * aceito, lista separada por vírgula, e um valor sem aspas tratado como o que é: não um entity tag.
 *
 * {@code University} serve de cobaia por ser a entidade mais simples do projeto; a versão vem de
 * {@code BaseEntity}, então qualquer entidade daria o mesmo resultado.
 */
class ETagUtilsTest {

    private static final long CURRENT_VERSION = 7L;

    private University universityAtVersion7() {
        University university = new University();
        ReflectionTestUtils.setField(university, "version", CURRENT_VERSION);
        return university;
    }

    @Test
    void required_ShouldReturnTheHeader_WhenPresent() {
        assertEquals("\"7\"", ETagUtils.required("\"7\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void required_ShouldThrowPreconditionRequired_WhenHeaderIsBlank(String ifMatch) {
        assertThrows(PreconditionRequiredException.class, () -> ETagUtils.required(ifMatch));
    }

    @Test
    void required_ShouldThrowPreconditionRequired_WhenHeaderIsAbsent() {
        // O controller declara o @RequestHeader como opcional para o Spring, então o ausente chega como null.
        PreconditionRequiredException exception = assertThrows(PreconditionRequiredException.class,
                () -> ETagUtils.required(null));

        assertEquals("The 'If-Match' header is required for this operation. Send the ETag returned by a previous read of this resource.",
                exception.getMessage());
    }

    @Test
    void requireMatch_ShouldPass_WhenTagIsTheCurrentVersion() {
        assertDoesNotThrow(() -> ETagUtils.requireMatch(universityAtVersion7(), "\"7\""));
    }

    @Test
    void requireMatch_ShouldPass_WhenTagIsTheWildcard() {
        // RFC 9110 §13.1.1: "*" casa com qualquer representação atual. A existência do recurso já foi
        // garantida pelo findById que antecede esta conferência.
        assertDoesNotThrow(() -> ETagUtils.requireMatch(universityAtVersion7(), "*"));
    }

    @Test
    void requireMatch_ShouldPass_WhenAnyTagOfTheListMatches() {
        assertDoesNotThrow(() -> ETagUtils.requireMatch(universityAtVersion7(), "\"5\", \"7\""));
    }

    @Test
    void requireMatch_ShouldThrowPreconditionFailed_WhenTagIsStale() {
        PreconditionFailedException exception = assertThrows(PreconditionFailedException.class,
                () -> ETagUtils.requireMatch(universityAtVersion7(), "\"6\""));

        assertEquals("The record was modified after the version sent in 'If-Match'. Reload the data and try again.",
                exception.getMessage());
    }

    @Test
    void requireMatch_ShouldThrowPreconditionFailed_WhenTagIsWeak() {
        // O If-Match exige comparação forte (RFC 9110 §13.1.1): um validador fraco não serve para decidir
        // uma escrita, mesmo carregando o mesmo número.
        assertThrows(PreconditionFailedException.class,
                () -> ETagUtils.requireMatch(universityAtVersion7(), "W/\"7\""));
    }

    @Test
    void requireMatch_ShouldThrowPreconditionFailed_WhenTagIsNotQuoted() {
        // Entity tag sem aspas não é entity tag: o parser não extrai nada e não há o que casar. Recusar como
        // pré-condição falha (e não como 400) é o que a RFC descreve — a condição simplesmente não se cumpre.
        assertThrows(PreconditionFailedException.class,
                () -> ETagUtils.requireMatch(universityAtVersion7(), "7"));
    }
}
