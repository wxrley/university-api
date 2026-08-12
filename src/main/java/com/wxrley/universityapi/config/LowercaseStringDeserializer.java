package com.wxrley.universityapi.config;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;

import java.util.Locale;

/**
 * Deserializer usado pelo campo alvo de {@link Lowercase}: estende {@link StringTrimDeserializer} (herda o
 * trim/null global) e converte o resultado para minúsculas.
 *
 * {@code Locale.ROOT}, mesmo cuidado de {@link UppercaseStringDeserializer} — evita o "İ"/"i" do locale
 * turco (aqui, na direção inversa: "I".toLowerCase() viraria "ı" sem ponto, não "i").
 */
public class LowercaseStringDeserializer extends StringTrimDeserializer {

    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) {
        String trimmed = super.deserialize(p, ctxt);
        return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
    }
}
