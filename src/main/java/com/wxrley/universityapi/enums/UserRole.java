package com.wxrley.universityapi.enums;

/**
 * Papel de autorização de um usuário: {@link #ADMIN} (acesso total) ou {@link #USER} (somente leitura nos
 * recursos de domínio).
 *
 * Persistido como texto ({@code @Enumerated(EnumType.STRING)} em {@code User.role}) e exposto ao Spring
 * Security como autoridade {@code ROLE_<nome>}.
 */
public enum UserRole {

    ADMIN,
    USER
}
