package com.wxrley.universityapi.model;

import com.wxrley.universityapi.enums.UniversityType;
import jakarta.persistence.*;

/**
 * Universidade — raiz do domínio acadêmico, à qual os departamentos pertencem.
 *
 * A sigla ({@code acronym}) é única no sistema. Herda id, auditoria ({@code createdAt}/
 * {@code updatedAt}) e a versão de lock otimista de {@link BaseEntity}.
 *
 * A relação 1 → N com {@code Department} é mapeada apenas pelo lado dono ({@code Department.university},
 * que carrega a FK {@code university_id}); esta entidade não mantém coleção inversa — a listagem de
 * departamentos de uma universidade é feita por query ({@code DepartmentRepository.findByUniversityId}).
 */
@Entity
@Table(name = "university")
public class University extends BaseEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name; // Nome

    @Column(name = "acronym", unique = true, nullable = false, length = 10)
    private String acronym; // Sigla

    @Enumerated(EnumType.STRING)
    @Column(name = "university_type", nullable = false, length = 20)
    private UniversityType universityType; // Tipo (Pública, Privada)

    public University() {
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

    public UniversityType getUniversityType() {
        return universityType;
    }

    public void setUniversityType(UniversityType universityType) {
        this.universityType = universityType;
    }
}
