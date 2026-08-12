package com.wxrley.universityapi.dto.request;

import com.wxrley.universityapi.config.Uppercase;
import com.wxrley.universityapi.validation.ExpiryAfterIssueDate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Payload de entrada para criar ou atualizar uma carteira de estudante.
 *
 * Validação de campo (obrigatoriedade, tamanho, emissão no passado/presente) nas anotações Bean Validation,
 * e a ordem das datas pela constraint de classe {@code @ExpiryAfterIssueDate} (validade posterior à
 * emissão); descrições e exemplos da API, nas {@code @Schema}. O {@code cardNumber} é {@code @Uppercase} —
 * a unicidade é case-sensitive no banco e o formato tem letras, então sem normalização "STU-2024-0001" e
 * "stu-2024-0001" seriam aceitos como carteiras distintas. O {@code studentId} (obrigatório, único) é
 * resolvido para entidade no service, que também valida ali a plausibilidade de {@code issueDate} contra a
 * idade do aluno. É mapeado para {@code StudentCard} pelo {@code StudentCardMapper}.
 */
@ExpiryAfterIssueDate
public class StudentCardRequestDTO {

    @Schema(description = "Unique student card number", examples = {"STU-2024-0001"})
    @NotBlank(message = "Card number is required")
    @Size(max = 50, message = "Card number must be at most 50 characters")
    @Uppercase
    private String cardNumber;

    // Plausibilidade contra a idade do aluno (issueDate não pode ser anterior ao aluno completar a idade
    // mínima) validada em StudentCardService.validateIssueDateAfterMinimumAge() — depende do birthDate do
    // Student resolvido no service, fora do alcance de uma constraint de Bean Validation deste DTO.
    @Schema(description = "Date the card was issued", examples = {"2024-03-01"})
    @NotNull(message = "Issue date is required")
    @PastOrPresent(message = "Issue date must be in the past or present")
    private LocalDate issueDate;

    // Ordem (validade posterior à emissão) validada pela constraint de classe @ExpiryAfterIssueDate,
    // que prende o erro no campo expiryDate. Sem @FutureOrPresent: ele travava o update de uma carteira
    // já vencida, cujo expiryDate (legítimo) cai no passado.
    @Schema(description = "Date the card expires", examples = {"2028-03-01"})
    @NotNull(message = "Expiry date is required")
    private LocalDate expiryDate;

    // FK validada em StudentCardService.create() e update() via studentRepository.findById()
    // Unicidade validada em StudentCardService.validateUniqueness() via existsByStudentId()
    @Schema(description = "Identifier of the student the card belongs to", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    @NotNull(message = "Student ID is required")
    private UUID studentId;

    public StudentCardRequestDTO() {
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public void setStudentId(UUID studentId) {
        this.studentId = studentId;
    }
}
