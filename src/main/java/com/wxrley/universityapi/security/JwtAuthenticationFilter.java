package com.wxrley.universityapi.security;

import com.wxrley.universityapi.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtro stateless de autenticação JWT, executado uma vez por requisição. Lê o token do
 * header {@code Authorization: Bearer ...}, valida-o via {@link JwtUtil} e, em caso de sucesso,
 * popula o {@code SecurityContext} com um {@code UsernamePasswordAuthenticationToken}. Sem
 * Bearer válido a requisição segue não autenticada — a recusa fica a cargo das regras do
 * {@link SecurityConfig}, não deste filtro. Registrado antes do
 * {@code UsernamePasswordAuthenticationFilter} na cadeia (ver {@link SecurityConfig}).
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserDetailsService userDetailsService) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authorizationHeader = request.getHeader("Authorization");

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7);

            try {
                Claims claims = jwtUtil.parseClaims(token);
                String username = claims.getSubject();

                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                    // Além do subject, o token só vale se seus dois claims baterem com o usuário recarregado
                    // do banco a cada request. A versão de credencial revoga os tokens emitidos antes de uma
                    // troca de senha, que a incrementa — sem estado de sessão no servidor. O id fecha o que o
                    // subject não fecha: um username pode ser renomeado, ou liberado por um delete e assumido
                    // por outro usuário, e sem esta checagem o token antigo autenticaria como o novo dono.
                    // O cast é seguro: o UserDetailsService do projeto (UserService) sempre retorna User.
                    User user = (User) userDetails;

                    if (jwtUtil.isTokenValid(claims, userDetails)
                            && jwtUtil.extractTokenVersion(claims) == user.getTokenVersion()
                            && user.getId().toString().equals(jwtUtil.extractUserId(claims))) {
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ignored) {
                // Token inválido/expirado/malformado ou usuário inexistente: ignora de propósito
                // e segue sem autenticar — a recusa (401/403) fica a cargo das regras de autorização.
            }
        }

        filterChain.doFilter(request, response);
    }
}
