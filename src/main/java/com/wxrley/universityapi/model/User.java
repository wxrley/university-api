package com.wxrley.universityapi.model;

import com.wxrley.universityapi.enums.UserRole;
import jakarta.persistence.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Entidade de usuário que também é o principal do Spring Security — implementa {@code UserDetails}, então
 * é carregada na autenticação e pelo {@code JwtAuthenticationFilter} a cada requisição.
 *
 * Carrega tokenVersion, a versão de credencial que permite revogar tokens JWT em aberto na troca de senha
 * (ver o comentário do campo). A invariante "≥1 admin" não vive aqui — é imposta no UserService.
 */
@Entity
@Table(name = "users")
public class User extends BaseEntity implements UserDetails {

    @Column(unique = true, nullable = false, length = 50)
    private String username; // Login do usuário

    @Column(nullable = false)
    private String password; // Senha criptografada (BCrypt)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role; // Papel do usuário (ADMIN, USER)

    // Versão das credenciais, para revogação de token JWT. NÃO confundir com o version do @Version
    // (BaseEntity), que é locking otimista. Este é incrementado quando a senha muda: o filtro JWT só
    // aceita um token cujo claim de versão seja igual a este valor — então tokens emitidos antes da
    // troca de senha deixam de valer.
    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;

    public User() {
    }

    /**
     * Retorna as permissões do usuário para o Spring Security.
     * Adiciona prefixo "ROLE_" ao role (ex: ADMIN → ROLE_ADMIN).
     * Usado pelo SecurityConfig.securityFilterChain() para verificar hasRole().
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /**
     * Retorna senha criptografada (BCrypt).
     * Usado pelo AuthenticationManager.authenticate() para comparar com a senha do login.
     */
    @Override
    public String getPassword() {
        return password;
    }

    /**
     * Retorna username (login).
     * Usado por JwtUtil.generateToken() como subject do token JWT.
     */
    @Override
    public String getUsername() {
        return username;
    }

    /**
     * Retorna true (contas nunca expiram neste sistema).
     */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * Retorna true (o bloqueio por tentativas de login não passa por este flag).
     *
     * O soft-lock após falhas sucessivas vive no LoginAttemptService e é cobrado pelo
     * AuthService.login antes de autenticar, com 429 — nunca chega até aqui.
     */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /**
     * Retorna true (senhas nunca expiram neste sistema).
     */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * Retorna true (contas nunca são desabilitadas neste sistema).
     */
    @Override
    public boolean isEnabled() {
        return true;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }

    public void setTokenVersion(int tokenVersion) {
        this.tokenVersion = tokenVersion;
    }
}
