package com.wxrley.universityapi.model;

import com.wxrley.universityapi.enums.EmployeeContractType;
import com.wxrley.universityapi.enums.EmployeePosition;
import jakarta.persistence.*;

/**
 * Funcionário — especialização de Staff (herança JOINED): herda identidade e department, e acrescenta
 * cargo e tipo de vínculo.
 */
@Entity
@Table(name = "employee")
public class Employee extends Staff {

    @Enumerated(EnumType.STRING)
    @Column(name = "position", nullable = false, length = 30)
    private EmployeePosition position;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false, length = 20)
    private EmployeeContractType contractType;

    public Employee() {
    }

    public EmployeePosition getPosition() {
        return position;
    }

    public void setPosition(EmployeePosition position) {
        this.position = position;
    }

    public EmployeeContractType getContractType() {
        return contractType;
    }

    public void setContractType(EmployeeContractType contractType) {
        this.contractType = contractType;
    }
}
