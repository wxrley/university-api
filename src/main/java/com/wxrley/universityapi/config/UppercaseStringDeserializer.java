package com.wxrley.universityapi.config;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;

import java.util.Locale;

/**
 * Deserializer usado pelo campo alvo de {@link Uppercase}: estende {@link StringTrimDeserializer} (herda o
 * trim/null global) e converte o resultado para maiúsculas.
 *
 * {@code Locale.ROOT}, não o locale default da JVM — evita o "i" sem ponto do locale turco, que faria
 * {@code toUpperCase()} de "i" virar "İ" em vez de "I" (mesmo motivo de {@code EnumUtils.normalizeEnumValue}).
 */
public class UppercaseStringDeserializer extends StringTrimDeserializer {

    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) {
        String trimmed = super.deserialize(p, ctxt);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
