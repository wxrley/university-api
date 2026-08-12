package com.wxrley.universityapi.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;

/**
 * Carteira de estudante — vínculo 1:1 unidirecional com um Student (só a carteira referencia o aluno).
 *
 * O número da carteira ({@code cardNumber}) é único e cada aluno tem no máximo uma carteira (FK
 * {@code student_id} única). Herda id, auditoria e versão de lock otimista de {@link BaseEntity}. As regras
 * de unicidade e o cascade de remoção ficam nos comentários do campo {@code student}.
 */
@Entity
@Table(name = "student_card", indexes = {
        @Index(name = "idx_student_card_student_id", columnList = "student_id")
})
public class StudentCard extends BaseEntity {

    @Column(name = "card_number", unique = true, nullable = false, length = 50)
    private String cardNumber; // Número da carteira

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate; // Data de emissão

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate; // Data de validade

    // Relacionamentos
    // 1 Carteira → 1 Aluno (lado dono — FK student_id nesta tabela)
    // unique: garante 1:1 no banco — cada aluno só pode ter uma carteira
    // Validação primária em StudentCardService.validateUniqueness() via existsByStudentId()
    // LAZY: carregado sob demanda, @EntityGraph em StudentCardRepository carrega junto nas listagens
    // @OnDelete(CASCADE): ao deletar o aluno, o banco apaga junto esta carteira 1:1 (FK on delete
    // cascade), sem buscar nem marcar a entidade na aplicação. Relação unidirecional: Student não
    // mapeia a carteira de volta.
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", unique = true, nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Student student;

    public StudentCard() {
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

    public Student getStudent() {
        return student;
    }

    public void setStudent(Student student) {
        this.student = student;
    }
}
