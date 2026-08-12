package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.UniversityService;
import com.wxrley.universityapi.util.ETagUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

import static com.wxrley.universityapi.config.OpenApiConfig.LOCATION_DESCRIPTION;
import static com.wxrley.universityapi.util.ETagUtils.ETAG_DESCRIPTION;
import static com.wxrley.universityapi.util.ETagUtils.IF_MATCH_DESCRIPTION;

/**
 * Endpoints REST de universidades sob {@code /universities}: listagem paginada, busca por id e o CRUD
 * (POST/PUT/DELETE restritos a ADMIN).
 *
 * Camada fina sobre o {@link UniversityService}: cada operação devolve um {@link ResponseEntity} (POST responde
 * {@code 201 Created} com header {@code Location}; PUT {@code 200}; DELETE {@code 204}). A busca por id e o POST
 * devolvem a versão do registro no header {@code ETag}, e PUT e DELETE exigem esse valor de volta no
 * {@code If-Match} — a pré-condição que impede sobrescrever a edição de quem chegou antes. A resposta do PUT não
 * traz {@code ETag} — ver {@link ETagUtils}. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/universities")
@Tag(name = "Universities", description = "University management")
public class UniversityController {

    private final UniversityService universityService;

    public UniversityController(UniversityService universityService) {
        this.universityService = universityService;
    }

    @GetMapping
    @Operation(summary = "List all universities")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<UniversityResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<UniversityResponseDTO> universities = universityService.findAll(pageable);
        return ResponseEntity.ok(universities);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get university by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "University found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "University not found")
    })
    public ResponseEntity<UniversityResponseDTO> findById(
            @Parameter(description = "University ID") @PathVariable UUID id) {
        Versioned<UniversityResponseDTO> university = universityService.findById(id);
        return ResponseEntity.ok().eTag(university.etag()).body(university.body());
    }

    @PostMapping
    @Operation(summary = "Create a new university")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "University created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the acronym is already registered"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate acronym")
    })
    public ResponseEntity<UniversityResponseDTO> create(@Valid @RequestBody UniversityRequestDTO dto) {
        Versioned<UniversityResponseDTO> createdUniversity = universityService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdUniversity.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdUniversity.etag()).body(createdUniversity.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update university")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "University updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, or the acronym is already registered"),
            @ApiResponse(responseCode = "404", description = "University not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate acronym, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<UniversityResponseDTO> update(
            @Parameter(description = "University ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody UniversityRequestDTO dto) {
        UniversityResponseDTO updatedUniversity = universityService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedUniversity);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete university")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "University deleted"),
            @ApiResponse(responseCode = "404", description = "University not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: the record has dependents and cannot be deleted, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "University ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        universityService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
