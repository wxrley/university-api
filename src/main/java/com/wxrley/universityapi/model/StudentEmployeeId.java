package com.wxrley.universityapi.model;

import jakarta.persistence.Embeddable;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * PK composta da associação {@link StudentEmployee}: o par (student_id, employee_id).
 *
 * Os campos são preenchidos pelo Hibernate a partir das associações de {@link StudentEmployee}
 * (via {@code @MapsId}); o {@code equals}/{@code hashCode} por valor é exigido pela JPA para uma
 * PK composta.
 */
@Embeddable
public class StudentEmployeeId implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private UUID studentId;
    private UUID employeeId;

    protected StudentEmployeeId() {
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StudentEmployeeId that)) return false;
        return Objects.equals(studentId, that.studentId) && Objects.equals(employeeId, that.employeeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId, employeeId);
    }
}
