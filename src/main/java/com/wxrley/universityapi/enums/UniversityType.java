package com.wxrley.universityapi.enums;

/**
 * Tipo administrativo de uma universidade: {@link #PUBLIC} ou {@link #PRIVATE}.
 *
 * Persistido como texto ({@code @Enumerated(EnumType.STRING)} em {@code University.universityType}).
 *
 * Não desserializa direto do JSON: o payload traz o tipo como texto, validado pelo {@code @ValueOfEnum} do
 * {@code UniversityRequestDTO} e convertido pelo {@code UniversityMapper}.
 */
public enum UniversityType {

    PUBLIC,  // pública
    PRIVATE  // privada
}
