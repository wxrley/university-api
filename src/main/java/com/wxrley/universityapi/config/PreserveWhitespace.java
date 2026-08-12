package com.wxrley.universityapi.config;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.deser.jdk.StringDeserializer;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String para opt-out do trim global aplicado por
 * {@link StringTrimDeserializer}, preservando whitespace nas bordas e o valor
 * original (string vazia não vira {@code null}).
 *
 * Implementada como meta-anotação Jackson via {@link JacksonAnnotationsInside}:
 * o framework expande para {@code @JsonDeserialize(using = StringDeserializer.class)}
 * em tempo de configuração, sem custo em runtime.
 *
 * Caso canônico — campos {@code password} dos {@code RequestDTO}. Senha é
 * blob opaco (OWASP ASVS V2.1.1, NIST SP 800-63B §5.1.1.2, RFC 8265): trim
 * silencioso violaria a integridade do segredo escolhido pelo usuário.
 *
 * Outros usos válidos: tokens, hashes, base64, ou qualquer campo onde
 * whitespace tenha significado e não possa ser normalizado.
 *
 * Auditoria de campos opacos no projeto: {@code grep -r "@PreserveWhitespace"}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@JacksonAnnotationsInside
@JsonDeserialize(using = StringDeserializer.class)
public @interface PreserveWhitespace {
}
