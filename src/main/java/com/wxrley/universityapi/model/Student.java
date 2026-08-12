package com.wxrley.universityapi.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;

/**
 * Aluno — pertence a um Department (obrigatório) e tem um Teacher orientador opcional.
 *
 * Identificado de forma única por {@code documentNumber} (CPF), {@code registrationNumber} (matrícula) e
 * {@code institutionalEmail}. Herda id, auditoria e versão de lock otimista de {@link BaseEntity}. As regras
 * de nulidade e a ação de delete de cada relação ficam nos comentários dos respectivos campos.
 */
@Entity
@Table(name = "student", indexes = {
        @Index(name = "idx_student_department_id", columnList = "department_id"),
        @Index(name = "idx_student_teacher_id", columnList = "teacher_id")
})
public class Student extends BaseEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name; // Nome

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate; // Data de nascimento

    @Column(name = "document_number", unique = true, nullable = false, length = 11)
    private String documentNumber;  // CPF

    @Column(name = "registration_number", unique = true, nullable = false, length = 20)
    private String registrationNumber; // Matrícula

    @Column(name = "institutional_email", unique = true, nullable = false, length = 100)
    private String institutionalEmail; // Email Institucional

    @Column(name = "phone", length = 20)
    private String phone; // Telefone

    // Relacionamentos
    // N Alunos → 1 Departamento (lado dono — FK department_id nesta tabela)
    // LAZY: carregado sob demanda, @EntityGraph em StudentRepository carrega junto nas listagens
    // Validado em StudentService.create() e update() via departmentRepository.findById()
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    // N Alunos → 1 Professor orientador (lado dono — FK teacher_id nesta tabela). Vínculo OPCIONAL:
    // teacher_id é nullable e @OnDelete(SET_NULL) zera a referência ao deletar o professor — o aluno
    // sobrevive sem orientador, pendente de reatribuição. Resolvido em StudentService via resolveTeacher().
    // LAZY: carregado sob demanda; @EntityGraph em StudentRepository carrega junto nas listagens.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Teacher teacher;

    public Student() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getInstitutionalEmail() {
        return institutionalEmail;
    }

    public void setInstitutionalEmail(String institutionalEmail) {
        this.institutionalEmail = institutionalEmail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public Teacher getTeacher() {
        return teacher;
    }

    public void setTeacher(Teacher teacher) {
        this.teacher = teacher;
    }
}
