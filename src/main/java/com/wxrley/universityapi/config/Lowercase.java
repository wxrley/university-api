package com.wxrley.universityapi.config;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String para normalização em minúsculas na desserialização, além do trim/null global que
 * {@link StringTrimDeserializer} já aplica (herdado por {@link LowercaseStringDeserializer} antes de
 * lowercasear).
 *
 * Implementada como meta-anotação Jackson via {@link JacksonAnnotationsInside}, no mesmo padrão de
 * {@link Uppercase}/{@link PreserveWhitespace}.
 *
 * Caso canônico — campos com constraint de unicidade case-sensitive no banco cujo identificador é
 * convencionalmente case-insensitive: e-mail ({@code institutionalEmail}, {@code contactEmail}) e
 * {@code username}. Sem normalização, "John@x.com"/"john@x.com" (ou "JohnSmith"/"johnsmith") seriam
 * aceitos como registros distintos.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@JacksonAnnotationsInside
@JsonDeserialize(using = LowercaseStringDeserializer.class)
public @interface Lowercase {
}
