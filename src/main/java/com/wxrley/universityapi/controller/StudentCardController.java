package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentCardResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.StudentCardService;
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
 * Endpoints REST de carteiras de estudante sob {@code /student-cards}: listagem, busca por id, busca pelo aluno
 * dono da carteira e o CRUD (POST/PUT/DELETE restritos a ADMIN).
 *
 * Camada fina sobre o {@link StudentCardService}: cada operação devolve um {@link ResponseEntity} (POST responde
 * {@code 201 Created} com header {@code Location}; PUT {@code 200}; DELETE {@code 204}). As duas buscas de
 * carteira única e o POST devolvem a versão do registro no header {@code ETag}, e PUT e DELETE exigem esse valor
 * de volta no {@code If-Match} — a pré-condição que impede sobrescrever a edição de quem chegou antes. A resposta
 * do PUT não traz {@code ETag} — ver {@link ETagUtils}. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/student-cards")
@Tag(name = "Student Cards", description = "Student card management")
public class StudentCardController {

    private final StudentCardService studentCardService;

    public StudentCardController(StudentCardService studentCardService) {
        this.studentCardService = studentCardService;
    }

    @GetMapping
    @Operation(summary = "List all student cards")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<StudentCardResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<StudentCardResponseDTO> studentCards = studentCardService.findAll(pageable);
        return ResponseEntity.ok(studentCards);
    }

    @GetMapping("/by-student/{studentId}")
    @Operation(summary = "Get the student card of a student")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Student card found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Student not found, or the student has no card")
    })
    public ResponseEntity<StudentCardResponseDTO> findByStudent(
            @Parameter(description = "Student ID") @PathVariable UUID studentId) {
        Versioned<StudentCardResponseDTO> studentCard = studentCardService.findByStudent(studentId);
        return ResponseEntity.ok().eTag(studentCard.etag()).body(studentCard.body());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get student card by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Student card found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Student card not found")
    })
    public ResponseEntity<StudentCardResponseDTO> findById(
            @Parameter(description = "Student card ID") @PathVariable UUID id) {
        Versioned<StudentCardResponseDTO> studentCard = studentCardService.findById(id);
        return ResponseEntity.ok().eTag(studentCard.etag()).body(studentCard.body());
    }

    @PostMapping
    @Operation(summary = "Create a new student card")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Student card created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, the card number is already registered, the student already has a card, or the issue date precedes the student's minimum enrollment age"),
            @ApiResponse(responseCode = "404", description = "Referenced student not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value")
    })
    public ResponseEntity<StudentCardResponseDTO> create(@Valid @RequestBody StudentCardRequestDTO dto) {
        Versioned<StudentCardResponseDTO> createdStudentCard = studentCardService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdStudentCard.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdStudentCard.etag()).body(createdStudentCard.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update student card")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Student card updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, the card number is already registered, the student already has a card, or the issue date precedes the student's minimum enrollment age"),
            @ApiResponse(responseCode = "404", description = "Student card not found, or referenced student not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<StudentCardResponseDTO> update(
            @Parameter(description = "Student card ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody StudentCardRequestDTO dto) {
        StudentCardResponseDTO updatedStudentCard = studentCardService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedStudentCard);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete student card")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Student card deleted"),
            @ApiResponse(responseCode = "404", description = "Student card not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Student card ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        studentCardService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
