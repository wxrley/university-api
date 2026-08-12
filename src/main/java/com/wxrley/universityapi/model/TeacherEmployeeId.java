package com.wxrley.universityapi.model;

import jakarta.persistence.Embeddable;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * PK composta da associação {@link TeacherEmployee}: o par (teacher_id, employee_id).
 *
 * Os campos são preenchidos pelo Hibernate a partir das associações de {@link TeacherEmployee}
 * (via {@code @MapsId}); o {@code equals}/{@code hashCode} por valor é exigido pela JPA para uma
 * PK composta.
 */
@Embeddable
public class TeacherEmployeeId implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private UUID teacherId;
    private UUID employeeId;

    protected TeacherEmployeeId() {
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TeacherEmployeeId that)) return false;
        return Objects.equals(teacherId, that.teacherId) && Objects.equals(employeeId, that.employeeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(teacherId, employeeId);
    }
}
