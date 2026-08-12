package com.wxrley.universityapi.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Departamento — unidade organizacional central do modelo: pertence a uma University e agrega os Teacher,
 * Employee e Student daquele departamento.
 *
 * Tem um chefe (head) opcional e polimórfico: qualquer Staff (Teacher ou Employee), referenciado por uma
 * única FK ao supertipo — inclusive de outro departamento (decisão registrada: não há regra que exija o
 * chefe pertencer ao departamento que chefia).
 *
 * As relações 1 → N com Teacher/Employee/Student são mapeadas apenas pelo lado dono
 * ({@code Staff.department} e {@code Student.department}, que carregam a FK {@code department_id});
 * esta entidade não mantém coleções inversas — as listagens por departamento são feitas por query
 * ({@code findByDepartmentId} no repositório de cada subtipo).
 */
@Entity
@Table(name = "department", indexes = {
        @Index(name = "idx_department_university_id", columnList = "university_id"),
        @Index(name = "idx_department_head_id", columnList = "head_id")
})
public class Department extends BaseEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name; // Nome

    @Column(name = "acronym", unique = true, nullable = false, length = 10)
    private String acronym; // Sigla

    @Column(name = "academic_unit", length = 100)
    private String academicUnit; // Unidade acadêmica

    // Chefe/coordenador do departamento — polimórfico (Teacher ou Employee), via FK real para Staff.
    // @OnDelete(SET_NULL): ao deletar o staff que é chefe, o banco zera head_id automaticamente.
    // Opcional (nullable).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Staff head;

    @Column(name = "contact_email", unique = true, length = 100)
    private String contactEmail; // Email de contato

    @Column(name = "phone", length = 20)
    private String phone; // Telefone

    @Column(name = "location", length = 150)
    private String location; // Localização física

    // Relacionamentos
    // N Departamentos → 1 Universidade (lado dono — FK university_id nesta tabela)
    // LAZY: carregado sob demanda, @EntityGraph em DepartmentRepository carrega junto nas listagens
    // Validado em DepartmentService.create() e update() via universityRepository.findById()
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "university_id", nullable = false)
    private University university;

    public Department() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAcronym() {
        return acronym;
    }

    public void setAcronym(String acronym) {
        this.acronym = acronym;
    }

    public String getAcademicUnit() {
        return academicUnit;
    }

    public void setAcademicUnit(String academicUnit) {
        this.academicUnit = academicUnit;
    }

    public Staff getHead() {
        return head;
    }

    public void setHead(Staff head) {
        this.head = head;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public University getUniversity() {
        return university;
    }

    public void setUniversity(University university) {
        this.university = university;
    }
}
