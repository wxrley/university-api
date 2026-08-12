package com.wxrley.universityapi.config;

import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;

import java.util.regex.Pattern;

/**
 * Deserializer global de Strings registrado automaticamente via {@link JacksonComponent}.
 *
 * Sobrescreve o {@link StringDeserializer} default do Jackson e é aplicado a
 * toda String desserializada de JSON nos {@code RequestDTO}.
 * Comportamento:
 *   - Remove whitespace das bordas usando regex Unicode-aware — cobre NBSP
 *       ({@code U+00A0}), ideographic space ({@code U+3000}) e demais
 *       caracteres da propriedade Unicode {@code \p{Whitespace}}.
 *   - Strings que ficam vazias após o strip (ou que já chegam vazias) são
 *       convertidas em {@code null}.
 *
 * Por que regex em vez de {@code String.strip()}:
 * {@code String.strip()} e {@code String.isBlank()} usam {@code Character.isWhitespace()},
 * que explicitamente exclui NBSP e outros non-breaking spaces (vide
 * Javadoc da JDK). O caso de uso real do trim é justamente colagem de Word/Slack
 * com NBSP invisível — confiar em {@code strip()} deixaria passar o sintoma
 * que motivou esta classe. {@link Pattern#UNICODE_CHARACTER_CLASS} faz
 * {@code \\s} casar a propriedade Unicode {@code \p{Whitespace}} completa.
 *
 * O motivo da centralização é compensar a limitação de {@code @NotBlank} com
 * non-breaking spaces (Hibernate Validator usa {@code Character.isWhitespace()},
 * que não cobre NBSP e outros non-breaking spaces). Sem o trim, esses caracteres
 * passariam pelo {@code @NotBlank} e seriam persistidos em campos como
 * {@code username}, {@code email} e identificadores.
 *
 * Atenção: {@code \p{Whitespace}} (logo, este trim) NÃO inclui o zero-width space
 * ({@code U+200B}) nem o BOM/word-joiner — não são whitespace Unicode.
 *
 * Opt-out por campo: para preservar whitespace e o valor
 * original em campos onde o whitespace tem significado (senhas, tokens,
 * hashes), anotar com {@link PreserveWhitespace}.
 *
 * Coberto por {@code StringTrimDeserializerTest}.
 */
@JacksonComponent
public class StringTrimDeserializer extends StringDeserializer {

    // Pré-compilado — roda em cada String desserializada (hot path).
    // UNICODE_CHARACTER_CLASS faz \s casar \p{Whitespace} (incluindo NBSP).
    private static final Pattern LEADING_TRAILING_WS =
            Pattern.compile("^\\s+|\\s+$", Pattern.UNICODE_CHARACTER_CLASS);

    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) {
        String value = super.deserialize(p, ctxt);
        if (value == null) {
            return null;
        }
        String stripped = LEADING_TRAILING_WS.matcher(value).replaceAll("");
        return stripped.isEmpty() ? null : stripped;
    }
}
