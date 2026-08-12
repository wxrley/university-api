package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.AuthLoginRequestDTO;
import com.wxrley.universityapi.dto.request.AuthRegisterRequestDTO;
import com.wxrley.universityapi.dto.response.AuthLoginResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import static com.wxrley.universityapi.config.OpenApiConfig.LOCATION_DESCRIPTION;
import static com.wxrley.universityapi.config.OpenApiConfig.WWW_AUTHENTICATE_DESCRIPTION;
import static com.wxrley.universityapi.util.ETagUtils.ETAG_DESCRIPTION;

/**
 * Endpoints REST públicos de autenticação sob {@code /auth}: {@code POST /register} (auto-cadastro como
 * USER) e {@code POST /login} (emissão de JWT).
 *
 * Camada fina sobre o {@link AuthService}: o register responde {@code 201 Created} com o usuário criado, a
 * versão do registro no header {@code ETag} e o {@code Location} apontando para {@code /users/{id}} — o
 * recurso não mora em {@code /auth/register}, por isso usa {@code fromCurrentContextPath()} (raiz da
 * aplicação) em vez do {@code fromCurrentRequest()} que os demais controllers usam; o login responde
 * {@code 200} com o token. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Authentication", description = "Login and user registration")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "User registered", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the username is already registered"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate username")
    })
    public ResponseEntity<UserResponseDTO> register(@Valid @RequestBody AuthRegisterRequestDTO dto) {
        Versioned<UserResponseDTO> createdUser = authService.register(dto);
        // O recurso criado mora em /users, não em /auth/register: fromCurrentContextPath() parte da raiz
        // da aplicação, não do path desta requisição (ver Javadoc da classe).
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/users/{id}").buildAndExpand(createdUser.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdUser.etag()).body(createdUser.body());
    }

    @PostMapping("/login")
    @Operation(summary = "Log in")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Login successful"),
            @ApiResponse(responseCode = "400", description = "Invalid data"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials (incorrect username or password)",
                    headers = @Header(name = HttpHeaders.WWW_AUTHENTICATE, description = WWW_AUTHENTICATE_DESCRIPTION,
                            schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "429", description = "Too many failed login attempts; the account is temporarily locked",
                    headers = @Header(name = HttpHeaders.RETRY_AFTER, description = "Seconds until the account soft-lock expires",
                            schema = @Schema(type = "integer", format = "int64")))
    })
    public ResponseEntity<AuthLoginResponseDTO> login(@Valid @RequestBody AuthLoginRequestDTO dto) {
        AuthLoginResponseDTO response = authService.login(dto);
        return ResponseEntity.ok(response);
    }
}
