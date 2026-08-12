package com.wxrley.universityapi.enums;

/**
 * Tipo de vínculo empregatício de um funcionário: {@link #PERMANENT}, {@link #STATUTORY}, {@link #OUTSOURCED}
 * ou {@link #SCHOLARSHIP_HOLDER}.
 *
 * Persistido como texto ({@code @Enumerated(EnumType.STRING)} em {@code Employee.contractType}).
 */
public enum EmployeeContractType {

    PERMANENT,           // CLT (contrato efetivo)
    STATUTORY,           // estatutário
    OUTSOURCED,          // terceirizado
    SCHOLARSHIP_HOLDER   // bolsista
}
