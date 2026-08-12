package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.DepartmentRequestDTO;
import com.wxrley.universityapi.dto.response.DepartmentResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.DepartmentService;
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
 * Endpoints REST de departamentos sob {@code /departments}: listagem (geral e por universidade), busca por id e o
 * CRUD (POST/PUT/DELETE restritos a ADMIN).
 *
 * Camada fina sobre o {@link DepartmentService}: cada operação devolve um {@link ResponseEntity} (POST responde
 * {@code 201 Created} com header {@code Location}; PUT {@code 200}; DELETE {@code 204}). A busca por id e o POST
 * devolvem a versão do registro no header {@code ETag}, e PUT e DELETE exigem esse valor de volta no
 * {@code If-Match} — a pré-condição que impede sobrescrever a edição de quem chegou antes. A resposta do PUT não
 * traz {@code ETag} — ver {@link ETagUtils}. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/departments")
@Tag(name = "Departments", description = "Department management")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    @Operation(summary = "List all departments")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<DepartmentResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<DepartmentResponseDTO> departments = departmentService.findAll(pageable);
        return ResponseEntity.ok(departments);
    }

    @GetMapping("/by-university/{universityId}")
    @Operation(summary = "List departments of a university")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "University not found")
    })
    public ResponseEntity<PageResponseDTO<DepartmentResponseDTO>> findByUniversity(
            @Parameter(description = "University ID") @PathVariable UUID universityId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<DepartmentResponseDTO> departments = departmentService.findByUniversity(universityId, pageable);
        return ResponseEntity.ok(departments);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get department by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Department found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Department not found")
    })
    public ResponseEntity<DepartmentResponseDTO> findById(
            @Parameter(description = "Department ID") @PathVariable UUID id) {
        Versioned<DepartmentResponseDTO> department = departmentService.findById(id);
        return ResponseEntity.ok().eTag(department.etag()).body(department.body());
    }

    @PostMapping
    @Operation(summary = "Create a new department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Department created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the acronym or contact email is already registered"),
            @ApiResponse(responseCode = "404", description = "Referenced university or head (staff) not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value")
    })
    public ResponseEntity<DepartmentResponseDTO> create(@Valid @RequestBody DepartmentRequestDTO dto) {
        Versioned<DepartmentResponseDTO> createdDepartment = departmentService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdDepartment.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdDepartment.etag()).body(createdDepartment.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Department updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, or the acronym or contact email is already registered"),
            @ApiResponse(responseCode = "404", description = "Department not found, or referenced university or head (staff) not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<DepartmentResponseDTO> update(
            @Parameter(description = "Department ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody DepartmentRequestDTO dto) {
        DepartmentResponseDTO updatedDepartment = departmentService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedDepartment);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Department deleted"),
            @ApiResponse(responseCode = "404", description = "Department not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: the record has dependents and cannot be deleted, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Department ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        departmentService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
