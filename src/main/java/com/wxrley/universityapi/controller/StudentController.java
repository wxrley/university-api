package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.StudentRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.StudentService;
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
 * Endpoints REST de alunos sob {@code /students}: listagem (geral, por departamento e por professor orientador),
 * busca por id, o CRUD (POST/PUT/DELETE restritos a ADMIN) e a consulta dos funcionários associados a um aluno.
 *
 * Camada fina sobre o {@link StudentService}: cada operação devolve um {@link ResponseEntity} (POST responde
 * {@code 201 Created} com header {@code Location}; PUT {@code 200}; DELETE {@code 204}). A busca por id e o POST
 * devolvem a versão do registro no header {@code ETag}, e PUT e DELETE exigem esse valor de volta no
 * {@code If-Match} — a pré-condição que impede sobrescrever a edição de quem chegou antes. A resposta do PUT não
 * traz {@code ETag} — ver {@link ETagUtils}. O contrato HTTP detalhado vive nas anotações
 * {@code @Operation}/{@code @ApiResponse}; documentação interativa no Swagger UI:
 * http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/students")
@Tag(name = "Students", description = "Student management")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    @Operation(summary = "List all students")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<StudentResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<StudentResponseDTO> students = studentService.findAll(pageable);
        return ResponseEntity.ok(students);
    }

    @GetMapping("/by-department/{departmentId}")
    @Operation(summary = "List students of a department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Department not found")
    })
    public ResponseEntity<PageResponseDTO<StudentResponseDTO>> findByDepartment(
            @Parameter(description = "Department ID") @PathVariable UUID departmentId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<StudentResponseDTO> students = studentService.findByDepartment(departmentId, pageable);
        return ResponseEntity.ok(students);
    }

    @GetMapping("/by-teacher/{teacherId}")
    @Operation(summary = "List students of a teacher")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Teacher not found")
    })
    public ResponseEntity<PageResponseDTO<StudentResponseDTO>> findByTeacher(
            @Parameter(description = "Teacher ID") @PathVariable UUID teacherId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<StudentResponseDTO> students = studentService.findByTeacher(teacherId, pageable);
        return ResponseEntity.ok(students);
    }

    @GetMapping("/{studentId}/employees")
    @Operation(summary = "List employees associated with a student")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Student not found")
    })
    public ResponseEntity<PageResponseDTO<EmployeeResponseDTO>> findEmployeesByStudent(
            @Parameter(description = "Student ID") @PathVariable UUID studentId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<EmployeeResponseDTO> employees = studentService.findEmployeesByStudent(studentId, pageable);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get student by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Student found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Student not found")
    })
    public ResponseEntity<StudentResponseDTO> findById(
            @Parameter(description = "Student ID") @PathVariable UUID id) {
        Versioned<StudentResponseDTO> student = studentService.findById(id);
        return ResponseEntity.ok().eTag(student.etag()).body(student.body());
    }

    @PostMapping
    @Operation(summary = "Create a new student")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Student created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the document number, registration number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Referenced department or teacher not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value")
    })
    public ResponseEntity<StudentResponseDTO> create(@Valid @RequestBody StudentRequestDTO dto) {
        Versioned<StudentResponseDTO> createdStudent = studentService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdStudent.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdStudent.etag()).body(createdStudent.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update student")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Student updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, or the document number, registration number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Student not found, or referenced department or teacher not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<StudentResponseDTO> update(
            @Parameter(description = "Student ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody StudentRequestDTO dto) {
        StudentResponseDTO updatedStudent = studentService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedStudent);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete student")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Student deleted"),
            @ApiResponse(responseCode = "404", description = "Student not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Student ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        studentService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
