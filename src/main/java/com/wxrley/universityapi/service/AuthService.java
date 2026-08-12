package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UserMapper;
import com.wxrley.universityapi.dto.request.AuthLoginRequestDTO;
import com.wxrley.universityapi.dto.request.AuthRegisterRequestDTO;
import com.wxrley.universityapi.dto.response.AuthLoginResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.exception.TooManyRequestsException;
import com.wxrley.universityapi.exception.ValidationException;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.security.JwtUtil;
import com.wxrley.universityapi.security.LoginAttemptService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Serviço da fronteira de autenticação: auto-cadastro e login com emissão de JWT.
 *
 * register cria sempre um usuário de papel USER (o auto-cadastro público) e devolve o {@code UserResponseDTO}
 * criado (via {@code UserMapper}) com a versão do registro, para o controller montar o {@code Location} de
 * {@code /users/{id}} e o {@code ETag}; a criação de usuários com papel arbitrário é do UserService. login
 * consulta o LoginAttemptService antes de autenticar — uma conta em soft-lock é recusada com 429 sem chegar
 * ao AuthenticationManager — e devolve o token amarrado ao id e ao tokenVersion atuais do usuário.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;
    private final UserMapper userMapper;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       AuthenticationManager authenticationManager,
                       LoginAttemptService loginAttemptService,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
        this.loginAttemptService = loginAttemptService;
        this.userMapper = userMapper;
    }

    /**
     * Auto-cadastro público: cria um usuário sempre com papel USER, com a senha em hash BCrypt.
     *
     * @param dto username e senha do novo usuário
     * @return o usuário criado, com a versão para o {@code ETag}
     * @throws ValidationException se o username já estiver cadastrado
     */
    @Transactional
    public Versioned<UserResponseDTO> register(AuthRegisterRequestDTO dto) {
        // O pré-check sinaliza username já registrado (400) vs livre (201): há enumeração de conta,
        // inerente a um cadastro de username único (CWE-204 — não se aceita duplicata em silêncio).
        // Tradeoff aceito: o login é enumeration-safe (401 genérico) e o /auth tem rate limit por IP na borda.
        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new ValidationException(List.of("username: Username already registered in the system"));
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRole(UserRole.USER);

        User savedUser = userRepository.save(user);
        return new Versioned<>(userMapper.toResponseDTO(savedUser), savedUser.getVersion());
    }

    /**
     * Autentica um usuário e emite o JWT, consultando antes o throttle anti-brute-force.
     *
     * @param dto username e senha
     * @return o token assinado, o username e o papel do usuário autenticado
     * @throws TooManyRequestsException se a conta estiver em soft-lock por excesso de falhas
     * @throws BadCredentialsException se o username ou a senha estiverem incorretos
     */
    @Transactional(readOnly = true)
    public AuthLoginResponseDTO login(AuthLoginRequestDTO dto) {
        String username = dto.getUsername();

        // Throttle anti-brute-force: se a conta está em soft-lock, recusa antes mesmo
        // de tentar autenticar (vira 429 no GlobalExceptionHandler).
        if (loginAttemptService.isBlocked(username)) {
            throw new TooManyRequestsException(
                    "Too many failed login attempts. Please try again later.",
                    loginAttemptService.blockedForSeconds(username));
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, dto.getPassword())
            );

            // Credencial válida: zera o contador de falhas do username.
            loginAttemptService.loginSucceeded(username);

            // O principal é a entidade User: o UserService (UserDetailsService) a retorna em
            // loadUserByUsername e o DaoAuthenticationProvider a usa como principal. Reusar
            // aqui evita uma segunda consulta por username.
            User user = (User) authentication.getPrincipal();
            String token = jwtUtil.generateToken(user, user.getTokenVersion(), user.getId());
            return new AuthLoginResponseDTO(token, user.getUsername(), user.getRole());
        } catch (BadCredentialsException ex) {
            // Cada credencial inválida conta para o soft-lock; o erro segue para o 401.
            loginAttemptService.loginFailed(username);
            throw ex;
        }
    }
}
