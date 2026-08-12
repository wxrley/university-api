package com.wxrley.universityapi.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * Associação N↔N entre {@link Student} e {@link Employee}, modelada como entidade de junção
 * (link entity) sobre a tabela {@code student_employee}.
 *
 * A junção é uma entidade — em vez de um {@code @ManyToMany} — porque cada FK precisa de
 * {@code @OnDelete(CASCADE)}: deletar um student ou um employee remove só as linhas de associação
 * dele, no banco, nunca o outro lado. O {@code @OnDelete} é gerado a partir destes {@code @ManyToOne}
 * (FK única, onde ele funciona); num {@code @ManyToMany} ele não geraria a ação. A chave é o próprio
 * par via {@code @MapsId} ({@link StudentEmployeeId}), garantindo unicidade do vínculo no banco.
 *
 * A PK composta indexa o par a partir de {@code student_id} (1ª coluna); o {@code @Index} em
 * {@code employee_id} cobre o lado reverso — buscar students por employee e o {@code ON DELETE CASCADE}
 * acionado ao deletar um employee.
 */
@Entity
@Table(name = "student_employee",
        indexes = @Index(name = "idx_student_employee_employee_id", columnList = "employee_id"))
public class StudentEmployee {

    @EmbeddedId
    private StudentEmployeeId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("studentId")
    @JoinColumn(name = "student_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("employeeId")
    @JoinColumn(name = "employee_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Employee employee;

    protected StudentEmployee() {
    }
}
