package com.wxrley.universityapi.model;

import com.wxrley.universityapi.enums.TeacherAcademicDegree;
import com.wxrley.universityapi.enums.TeacherWorkSchedule;
import jakarta.persistence.*;

/**
 * Professor — especialização de Staff (herança JOINED): herda identidade e department, e acrescenta
 * titulação acadêmica, área de atuação e regime de trabalho.
 *
 * A relação 1 → N com os alunos orientandos é mapeada apenas pelo lado dono ({@code Student.teacher},
 * que carrega a FK {@code teacher_id} com ON DELETE SET NULL); esta entidade não mantém coleção
 * inversa — a listagem de orientandos é feita por query ({@code StudentRepository.findByTeacherId}).
 */
@Entity
@Table(name = "teacher")
public class Teacher extends Staff {

    @Enumerated(EnumType.STRING)
    @Column(name = "academic_degree", nullable = false, length = 20)
    private TeacherAcademicDegree academicDegree;

    @Column(name = "work_area", length = 100)
    private String workArea;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_schedule", nullable = false, length = 25)
    private TeacherWorkSchedule workSchedule;

    public Teacher() {
    }

    public TeacherAcademicDegree getAcademicDegree() {
        return academicDegree;
    }

    public void setAcademicDegree(TeacherAcademicDegree academicDegree) {
        this.academicDegree = academicDegree;
    }

    public String getWorkArea() {
        return workArea;
    }

    public void setWorkArea(String workArea) {
        this.workArea = workArea;
    }

    public TeacherWorkSchedule getWorkSchedule() {
        return workSchedule;
    }

    public void setWorkSchedule(TeacherWorkSchedule workSchedule) {
        this.workSchedule = workSchedule;
    }
}
