package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.TeacherRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.TeacherService;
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
 * Endpoints REST de professores sob {@code /teachers}: listagem (geral e por departamento), busca por id, o CRUD
 * (POST/PUT/DELETE restritos a ADMIN) e a consulta dos funcionários associados a um professor.
 *
 * Camada fina sobre o {@link TeacherService}: cada operação devolve um {@link ResponseEntity} (POST responde
 * {@code 201 Created} com header {@code Location}; PUT {@code 200}; DELETE {@code 204}). A busca por id e o POST
 * devolvem a versão do registro no header {@code ETag}, e PUT e DELETE exigem esse valor de volta no
 * {@code If-Match} — a pré-condição que impede sobrescrever a edição de quem chegou antes. A resposta do PUT não
 * traz {@code ETag} — ver {@link ETagUtils}. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/teachers")
@Tag(name = "Teachers", description = "Teacher management")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @GetMapping
    @Operation(summary = "List all teachers")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<TeacherResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<TeacherResponseDTO> teachers = teacherService.findAll(pageable);
        return ResponseEntity.ok(teachers);
    }

    @GetMapping("/by-department/{departmentId}")
    @Operation(summary = "List teachers of a department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Department not found")
    })
    public ResponseEntity<PageResponseDTO<TeacherResponseDTO>> findByDepartment(
            @Parameter(description = "Department ID") @PathVariable UUID departmentId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<TeacherResponseDTO> teachers = teacherService.findByDepartment(departmentId, pageable);
        return ResponseEntity.ok(teachers);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get teacher by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Teacher found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Teacher not found")
    })
    public ResponseEntity<TeacherResponseDTO> findById(
            @Parameter(description = "Teacher ID") @PathVariable UUID id) {
        Versioned<TeacherResponseDTO> teacher = teacherService.findById(id);
        return ResponseEntity.ok().eTag(teacher.etag()).body(teacher.body());
    }

    @PostMapping
    @Operation(summary = "Create a new teacher")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Teacher created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the document number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Referenced department not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value")
    })
    public ResponseEntity<TeacherResponseDTO> create(@Valid @RequestBody TeacherRequestDTO dto) {
        Versioned<TeacherResponseDTO> createdTeacher = teacherService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdTeacher.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdTeacher.etag()).body(createdTeacher.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update teacher")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Teacher updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, or the document number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Teacher not found, or referenced department not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<TeacherResponseDTO> update(
            @Parameter(description = "Teacher ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody TeacherRequestDTO dto) {
        TeacherResponseDTO updatedTeacher = teacherService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedTeacher);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete teacher")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Teacher deleted"),
            @ApiResponse(responseCode = "404", description = "Teacher not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Teacher ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        teacherService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{teacherId}/employees")
    @Operation(summary = "List employees associated with a teacher")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Teacher not found")
    })
    public ResponseEntity<PageResponseDTO<EmployeeResponseDTO>> findEmployeesByTeacher(
            @Parameter(description = "Teacher ID") @PathVariable UUID teacherId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<EmployeeResponseDTO> employees = teacherService.findEmployeesByTeacher(teacherId, pageable);
        return ResponseEntity.ok(employees);
    }
}
