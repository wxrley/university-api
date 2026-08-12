package com.wxrley.universityapi.config;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String para normalização em maiúsculas na desserialização, além do trim/null global que
 * {@link StringTrimDeserializer} já aplica (herdado por {@link UppercaseStringDeserializer} antes de
 * uppercasear).
 *
 * Implementada como meta-anotação Jackson via {@link JacksonAnnotationsInside}, no mesmo padrão de
 * {@link PreserveWhitespace}.
 *
 * Caso canônico — campos de sigla ({@code acronym}) com constraint de unicidade case-sensitive no banco
 * (Postgres não faz {@code citext} nem índice funcional em {@code LOWER()} aqui): sem normalização, "UC" e
 * "uc" seriam aceitos como registros distintos.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@JacksonAnnotationsInside
@JsonDeserialize(using = UppercaseStringDeserializer.class)
public @interface Uppercase {
}
