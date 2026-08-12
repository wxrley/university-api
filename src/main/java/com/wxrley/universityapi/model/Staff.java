package com.wxrley.universityapi.model;

import jakarta.persistence.*;

/**
 * Superclasse abstrata de todo membro do quadro de pessoal — estendida por Teacher e Employee.
 * Centraliza a identidade comum (name, documentNumber, institutionalEmail, phone) e o department
 * a que a pessoa pertence.
 *
 * Herança JOINED: cada Staff é uma linha na tabela staff (chaveada pelo id de BaseEntity), e cada
 * subtipo tem a sua tabela (teacher, employee) com PK = FK para staff. Isso preserva os FKs
 * type-safe e o SQL nativo das M2M dos subtipos, e dá a documentNumber e institutionalEmail
 * unicidade GLOBAL entre todo o staff (a constraint vive na tabela staff).
 *
 * Existir como entidade própria é o que permite Department.head referenciar qualquer Staff por uma
 * única FK (chefe polimórfico — Teacher ou Employee).
 */
@Entity
@Table(name = "staff", indexes = {
        @Index(name = "idx_staff_department_id", columnList = "department_id")
})
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Staff extends BaseEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "document_number", unique = true, nullable = false, length = 11)
    private String documentNumber;

    @Column(name = "institutional_email", unique = true, nullable = false, length = 100)
    private String institutionalEmail;

    @Column(name = "phone", length = 20)
    private String phone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    protected Staff() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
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
}
