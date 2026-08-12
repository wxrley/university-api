package com.wxrley.universityapi.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * Emissão e verificação de JWTs assinados com HMAC, com a chave derivada de {@code jwt.secret} e validade
 * de {@code jwt.expiration} ms. Emite o token na autenticação (via {@code AuthService}) e expõe o
 * parse/checagem de claims usado pelo {@link JwtAuthenticationFilter} a cada requisição.
 *
 * Mantido desacoplado da entidade {@code User}: a versão de credencial e o identificador do usuário trafegam
 * como parâmetro/claim, não são lidos do modelo.
 */
@Component
public class JwtUtil {

    // Nome do claim que carrega a versão de credencial do usuário (revogação na troca de senha).
    private static final String TOKEN_VERSION_CLAIM = "tokenVersion";

    // Nome do claim que carrega o id do usuário (amarra o token à identidade, que o username não fixa).
    private static final String USER_ID_CLAIM = "uid";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private Long expiration;

    private SecretKey signingKey;

    @PostConstruct
    private void init() {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private SecretKey getSigningKey() {
        return signingKey;
    }

    /**
     * Gera um JWT assinado para o usuário, usando o username como subject. Define issuedAt
     * no instante atual e expiration somando jwt.expiration (em ms) a esse instante, e assina
     * com HMAC usando a chave derivada de jwt.secret.
     *
     * Grava ainda dois claims que amarram o token ao usuário que o recebeu, ambos conferidos pelo filtro a
     * cada request. A versão de credencial cobre a troca de senha: um token com versão defasada (senha
     * trocada após a emissão) é rejeitado. O id cobre o que o subject não garante — um username pode ser
     * renomeado, ou liberado por um delete e assumido por outro usuário, enquanto o id nunca é reaproveitado.
     * Os dois são recebidos como parâmetro — e não lidos da entidade — para manter o JwtUtil desacoplado do
     * modelo User.
     *
     * @param userDetails usuário autenticado; seu username vira o subject do token
     * @param tokenVersion versão de credencial do usuário no momento da emissão
     * @param userId identificador do usuário a quem o token é emitido
     * @return o JWT compacto, sem o prefixo "Bearer "
     */
    public String generateToken(UserDetails userDetails, int tokenVersion, UUID userId) {
        Date now = new Date();
        Date expirationDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim(TOKEN_VERSION_CLAIM, tokenVersion)
                .claim(USER_ID_CLAIM, userId.toString())
                .issuedAt(now)
                .expiration(expirationDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Faz o parse do token e retorna seus claims, verificando a assinatura HMAC e a
     * expiração de uma só vez — parseSignedClaims (jjwt) lança se a assinatura não
     * confere ou se o token expirou. Logo, quem chama não precisa de uma checagem de
     * expiração separada.
     *
     * @param token JWT compacto, sem o prefixo "Bearer "
     * @return os claims já verificados
     * @throws io.jsonwebtoken.JwtException se a assinatura for inválida ou o token expirou
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Lê a versão de credencial gravada no token. Lê via {@link Number} (e não Integer direto) para não
     * depender de o desserializador JSON ter materializado o número como Integer ou Long. Um token sem o
     * claim retorna -1, que nunca casa com a versão de um usuário (sempre {@code >= 0}); logo o filtro o
     * trata como inválido.
     *
     * @param claims claims já verificados por parseClaims
     * @return a versão de credencial do token, ou -1 se o claim não existir
     */
    public int extractTokenVersion(Claims claims) {
        Object value = claims.get(TOKEN_VERSION_CLAIM);
        return (value instanceof Number number) ? number.intValue() : -1;
    }

    /**
     * Lê o id do usuário gravado no token, na forma textual do {@link UUID}. Um token sem o claim retorna
     * {@code null}, que nunca casa com o id de um usuário carregado do banco; logo o filtro o trata como
     * inválido.
     *
     * @param claims claims já verificados por parseClaims
     * @return o id do usuário gravado no token, ou {@code null} se o claim não existir
     */
    public String extractUserId(Claims claims) {
        Object value = claims.get(USER_ID_CLAIM);
        return (value instanceof String userId) ? userId : null;
    }

    /**
     * Confirma que os claims pertencem ao usuário esperado, comparando o subject do
     * token com o username. Assinatura e expiração já foram garantidas por parseClaims —
     * aqui resta apenas a checagem de identidade.
     *
     * @param claims claims já verificados por parseClaims
     * @param userDetails usuário carregado a partir do subject do token
     * @return true se o subject do token corresponde ao username
     */
    public boolean isTokenValid(Claims claims, UserDetails userDetails) {
        return userDetails.getUsername().equals(claims.getSubject());
    }
}
