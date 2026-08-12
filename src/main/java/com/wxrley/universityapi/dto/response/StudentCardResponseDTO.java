package com.wxrley.universityapi.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Projeção de saída de uma carteira de estudante nas respostas da API.
 *
 * Envelope plano com os dados da carteira e o aluno achatado em {@code studentId}/{@code studentName}/
 * {@code studentRegistrationNumber} (preenchidos pelo {@code StudentCardMapper}), além do id e dos
 * timestamps de auditoria. Descrições e exemplos do OpenAPI vêm das anotações {@code @Schema}.
 */
public class StudentCardResponseDTO {

    @Schema(description = "Unique identifier of the student card", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID id;

    @Schema(description = "Student card number", examples = {"STU-2024-0001"})
    private String cardNumber;

    @Schema(description = "Date the card was issued", examples = {"2024-03-01"})
    private LocalDate issueDate;

    @Schema(description = "Date the card expires", examples = {"2028-03-01"})
    private LocalDate expiryDate;

    // Dados do aluno vinculado, mapeados pelo StudentCardMapper a partir de StudentCard.student
    @Schema(description = "Unique identifier of the card's student", examples = {"3fa85f64-5717-4562-b3fc-2c963f66afa6"})
    private UUID studentId;

    @Schema(description = "Name of the card's student", examples = {"John Smith"})
    private String studentName;

    @Schema(description = "Registration number of the card's student", examples = {"2024001234"})
    private String studentRegistrationNumber;

    @Schema(description = "Timestamp when the student card was created", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant createdAt;

    @Schema(description = "Timestamp when the student card was last updated", examples = {"2026-06-24T12:00:00.482913Z"})
    private Instant updatedAt;

    public StudentCardResponseDTO() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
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

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStudentRegistrationNumber() {
        return studentRegistrationNumber;
    }

    public void setStudentRegistrationNumber(String studentRegistrationNumber) {
        this.studentRegistrationNumber = studentRegistrationNumber;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
