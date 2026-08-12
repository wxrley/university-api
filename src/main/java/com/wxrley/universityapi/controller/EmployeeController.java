package com.wxrley.universityapi.controller;

import com.wxrley.universityapi.dto.request.EmployeeRequestDTO;
import com.wxrley.universityapi.dto.response.EmployeeResponseDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.StudentResponseDTO;
import com.wxrley.universityapi.dto.response.TeacherResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.service.EmployeeAssociationService;
import com.wxrley.universityapi.service.EmployeeService;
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
 * Endpoints REST de funcionários sob {@code /employees}: listagem (geral e por departamento), busca por id, o CRUD
 * (POST/PUT/DELETE restritos a ADMIN) e as associações M2M com professores e alunos (listar, associar e
 * desassociar).
 *
 * Camada fina sobre o {@link EmployeeService} (ciclo de vida) e o {@link EmployeeAssociationService} (associações):
 * cada operação devolve um {@link ResponseEntity} (o POST de criação responde {@code 201 Created} com header
 * {@code Location}; PUT {@code 200}; DELETE e associações {@code 204}). A busca por id e o POST devolvem a versão
 * do registro no header {@code ETag}, e PUT e DELETE exigem esse valor de volta no {@code If-Match} — a
 * pré-condição que impede sobrescrever a edição de quem chegou antes; as rotas de associação ficam de fora, porque
 * as link entities não têm versão própria. A resposta do PUT não traz {@code ETag} — ver {@link ETagUtils}. O
 * contrato HTTP detalhado vive nas anotações {@code @Operation}/{@code @ApiResponse}; documentação interativa no
 * Swagger UI: http://localhost:8080/swagger-ui/index.html
 */
@RestController
@RequestMapping("/employees")
@Tag(name = "Employees", description = "Employee management")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeAssociationService employeeAssociationService;

    public EmployeeController(EmployeeService employeeService,
                             EmployeeAssociationService employeeAssociationService) {
        this.employeeService = employeeService;
        this.employeeAssociationService = employeeAssociationService;
    }

    @GetMapping
    @Operation(summary = "List all employees")
    @ApiResponse(responseCode = "200", description = "List returned")
    public ResponseEntity<PageResponseDTO<EmployeeResponseDTO>> findAll(
            @ParameterObject Pageable pageable) {
        PageResponseDTO<EmployeeResponseDTO> employees = employeeService.findAll(pageable);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/by-department/{departmentId}")
    @Operation(summary = "List employees of a department")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Department not found")
    })
    public ResponseEntity<PageResponseDTO<EmployeeResponseDTO>> findByDepartment(
            @Parameter(description = "Department ID") @PathVariable UUID departmentId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<EmployeeResponseDTO> employees = employeeService.findByDepartment(departmentId, pageable);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get employee by ID")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Employee found", headers = @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "404", description = "Employee not found")
    })
    public ResponseEntity<EmployeeResponseDTO> findById(
            @Parameter(description = "Employee ID") @PathVariable UUID id) {
        Versioned<EmployeeResponseDTO> employee = employeeService.findById(id);
        return ResponseEntity.ok().eTag(employee.etag()).body(employee.body());
    }

    @PostMapping
    @Operation(summary = "Create a new employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Employee created", headers = {
                    @Header(name = HttpHeaders.LOCATION, description = LOCATION_DESCRIPTION, schema = @Schema(type = "string")),
                    @Header(name = HttpHeaders.ETAG, description = ETAG_DESCRIPTION, schema = @Schema(type = "string"))
            }),
            @ApiResponse(responseCode = "400", description = "Invalid data, or the document number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Referenced department not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value")
    })
    public ResponseEntity<EmployeeResponseDTO> create(@Valid @RequestBody EmployeeRequestDTO dto) {
        Versioned<EmployeeResponseDTO> createdEmployee = employeeService.create(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(createdEmployee.body().getId()).toUri();
        return ResponseEntity.created(location).eTag(createdEmployee.etag()).body(createdEmployee.body());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Employee updated"),
            @ApiResponse(responseCode = "400", description = "Invalid data, a malformed identifier in the URL, or the document number or institutional email is already registered"),
            @ApiResponse(responseCode = "404", description = "Employee not found, or referenced department not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: concurrent registration with a duplicate unique value, or a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<EmployeeResponseDTO> update(
            @Parameter(description = "Employee ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody EmployeeRequestDTO dto) {
        EmployeeResponseDTO updatedEmployee = employeeService.update(id, dto, ETagUtils.required(ifMatch));
        return ResponseEntity.ok(updatedEmployee);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Employee deleted"),
            @ApiResponse(responseCode = "404", description = "Employee not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: a simultaneous request modified the record"),
            @ApiResponse(responseCode = "412", description = "Precondition failed: the record was modified after the version sent in 'If-Match'"),
            @ApiResponse(responseCode = "428", description = "Precondition required: the 'If-Match' header is missing")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Employee ID") @PathVariable UUID id,
            @Parameter(description = IF_MATCH_DESCRIPTION, required = true) @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        employeeService.delete(id, ETagUtils.required(ifMatch));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{employeeId}/teachers")
    @Operation(summary = "List teachers associated with an employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Employee not found")
    })
    public ResponseEntity<PageResponseDTO<TeacherResponseDTO>> findTeachersByEmployee(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<TeacherResponseDTO> teachers = employeeAssociationService.findTeachersByEmployee(employeeId, pageable);
        return ResponseEntity.ok(teachers);
    }

    @GetMapping("/{employeeId}/students")
    @Operation(summary = "List students associated with an employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "List returned"),
            @ApiResponse(responseCode = "404", description = "Employee not found")
    })
    public ResponseEntity<PageResponseDTO<StudentResponseDTO>> findStudentsByEmployee(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @ParameterObject Pageable pageable) {
        PageResponseDTO<StudentResponseDTO> students = employeeAssociationService.findStudentsByEmployee(employeeId, pageable);
        return ResponseEntity.ok(students);
    }

    @PostMapping("/{employeeId}/teachers/{teacherId}")
    @Operation(summary = "Associate teacher with employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Association completed"),
            @ApiResponse(responseCode = "404", description = "Employee or teacher not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: the association already exists")
    })
    public ResponseEntity<Void> associateTeacher(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @Parameter(description = "Teacher ID") @PathVariable UUID teacherId) {
        employeeAssociationService.associateTeacher(employeeId, teacherId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{employeeId}/teachers/{teacherId}")
    @Operation(summary = "Disassociate teacher from employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Disassociation completed"),
            @ApiResponse(responseCode = "404", description = "Employee, teacher or association not found")
    })
    public ResponseEntity<Void> disassociateTeacher(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @Parameter(description = "Teacher ID") @PathVariable UUID teacherId) {
        employeeAssociationService.disassociateTeacher(employeeId, teacherId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{employeeId}/students/{studentId}")
    @Operation(summary = "Associate student with employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Association completed"),
            @ApiResponse(responseCode = "404", description = "Employee or student not found"),
            @ApiResponse(responseCode = "409", description = "Conflict: the association already exists")
    })
    public ResponseEntity<Void> associateStudent(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @Parameter(description = "Student ID") @PathVariable UUID studentId) {
        employeeAssociationService.associateStudent(employeeId, studentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{employeeId}/students/{studentId}")
    @Operation(summary = "Disassociate student from employee")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Disassociation completed"),
            @ApiResponse(responseCode = "404", description = "Employee, student or association not found")
    })
    public ResponseEntity<Void> disassociateStudent(
            @Parameter(description = "Employee ID") @PathVariable UUID employeeId,
            @Parameter(description = "Student ID") @PathVariable UUID studentId) {
        employeeAssociationService.disassociateStudent(employeeId, studentId);
        return ResponseEntity.noContent().build();
    }
}
