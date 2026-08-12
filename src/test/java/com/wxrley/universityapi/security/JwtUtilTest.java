package com.wxrley.universityapi.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Teste unitário (JUnit 5) do {@link JwtUtil}, exercitando o ciclo de vida de um JWT sem subir o contexto
 * Spring: o {@code secret}/{@code expiration} ({@code @Value}) e o {@code init()} ({@code @PostConstruct})
 * são injetados/disparados manualmente via {@code ReflectionTestUtils}.
 *
 * Cobre a geração de token (não nulo/não vazio), a validação de identidade por subject ({@code isTokenValid}
 * verdadeiro para o mesmo username, falso para outro), o round-trip dos dois claims que amarram o token ao
 * usuário — o valor escrito em {@code generateToken} é o lido por {@code extractTokenVersion} e por
 * {@code extractUserId}, com os fallbacks {@code -1} e {@code null} para token sem o claim —, e as duas
 * rejeições do {@code parseClaims}: token expirado — construindo um {@code JwtUtil} dedicado com
 * {@code expiration = 0} — e assinatura inválida (token emitido com outra chave).
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-hs256-with-at-least-256-bits";
    private static final UUID USER_ID = UUID.randomUUID();

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", SECRET);
        ReflectionTestUtils.setField(jwtUtil, "expiration", 3600000L);
        // Chamar init() manualmente pois @PostConstruct não roda sem Spring
        ReflectionTestUtils.invokeMethod(jwtUtil, "init");
    }

    private UserDetails createUserDetails(String username) {
        return new User(username, "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    // Token sem os claims customizados, assinado com a MESMA chave: assinatura e expiração conferem, então
    // o que resta ao teste é o fallback de cada extrator diante do claim ausente.
    private String tokenWithoutCustomClaims() {
        return Jwts.builder()
                .subject("teacher1")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void generateToken_ShouldReturnNonNullToken() {
        // Arrange
        UserDetails userDetails = createUserDetails("teacher1");

        // Act
        String token = jwtUtil.generateToken(userDetails, 0, USER_ID);

        // Assert
        assertNotNull(token);
        assertFalse(token.isEmpty());
    }

    @Test
    void isTokenValid_ShouldReturnTrue_WhenTokenMatchesUser() {
        // Arrange
        UserDetails userDetails = createUserDetails("teacher1");
        String token = jwtUtil.generateToken(userDetails, 0, USER_ID);
        Claims claims = jwtUtil.parseClaims(token);

        // Act
        boolean isValid = jwtUtil.isTokenValid(claims, userDetails);

        // Assert
        assertTrue(isValid);
    }

    @Test
    void isTokenValid_ShouldReturnFalse_WhenUsernameDoesNotMatch() {
        // Arrange
        UserDetails userDetails = createUserDetails("teacher1");
        UserDetails otherUser = createUserDetails("teacher2");
        String token = jwtUtil.generateToken(userDetails, 0, USER_ID);
        Claims claims = jwtUtil.parseClaims(token);

        // Act
        boolean isValid = jwtUtil.isTokenValid(claims, otherUser);

        // Assert
        assertFalse(isValid);
    }

    @Test
    void parseClaims_ShouldThrow_WhenTokenIsExpired() {
        // Arrange
        JwtUtil expiredJwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(expiredJwtUtil, "secret", SECRET);
        ReflectionTestUtils.setField(expiredJwtUtil, "expiration", 0L);
        ReflectionTestUtils.invokeMethod(expiredJwtUtil, "init");

        UserDetails userDetails = createUserDetails("teacher1");
        String token = expiredJwtUtil.generateToken(userDetails, 0, USER_ID);

        // Act & Assert
        assertThrows(JwtException.class,
                () -> expiredJwtUtil.parseClaims(token));
    }

    @Test
    void parseClaims_ShouldThrowJwtException_WhenSignatureIsInvalid() {
        // Arrange — token emitido com OUTRA chave: a verificação de assinatura deve rejeitá-lo
        JwtUtil otherKeyJwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(otherKeyJwtUtil, "secret", "another-secret-key-for-hs256-with-256-bits!!");
        ReflectionTestUtils.setField(otherKeyJwtUtil, "expiration", 3600000L);
        ReflectionTestUtils.invokeMethod(otherKeyJwtUtil, "init");

        UserDetails userDetails = createUserDetails("teacher1");
        String forgedToken = otherKeyJwtUtil.generateToken(userDetails, 0, USER_ID);

        // Act & Assert
        assertThrows(JwtException.class,
                () -> jwtUtil.parseClaims(forgedToken));
    }

    @Test
    void extractTokenVersion_ShouldReturnVersionWrittenIntoToken() {
        // Arrange
        UserDetails userDetails = createUserDetails("teacher1");
        String token = jwtUtil.generateToken(userDetails, 7, USER_ID);
        Claims claims = jwtUtil.parseClaims(token);

        // Act & Assert
        assertEquals(7, jwtUtil.extractTokenVersion(claims));
    }

    @Test
    void extractTokenVersion_ShouldReturnMinusOne_WhenClaimIsAbsent() {
        // Arrange — o fallback -1 nunca casa com a versão real de um usuário (sempre >= 0), invalidando o token.
        Claims claims = jwtUtil.parseClaims(tokenWithoutCustomClaims());

        // Act & Assert
        assertEquals(-1, jwtUtil.extractTokenVersion(claims));
    }

    @Test
    void extractUserId_ShouldReturnIdWrittenIntoToken() {
        // Arrange
        UserDetails userDetails = createUserDetails("teacher1");
        String token = jwtUtil.generateToken(userDetails, 0, USER_ID);
        Claims claims = jwtUtil.parseClaims(token);

        // Act & Assert
        assertEquals(USER_ID.toString(), jwtUtil.extractUserId(claims));
    }

    @Test
    void extractUserId_ShouldReturnNull_WhenClaimIsAbsent() {
        // Arrange — o fallback null nunca casa com o id de um usuário carregado do banco, invalidando o token.
        Claims claims = jwtUtil.parseClaims(tokenWithoutCustomClaims());

        // Act & Assert
        assertNull(jwtUtil.extractUserId(claims));
    }
}
