package com.wxrley.universityapi.enums;

/**
 * Cargo de um funcionário, agrupado por área (acessibilidade, apoio pedagógico, laboratórios, biblioteca,
 * secretaria, TI, RH, financeiro, administrativo e infraestrutura).
 *
 * Persistido como texto ({@code @Enumerated(EnumType.STRING)} em {@code Employee.position}).
 */
public enum EmployeePosition {

    // ACESSIBILIDADE E INCLUSÃO
    SIGN_LANGUAGE_INTERPRETER, // intérprete de Libras
    ACCESSIBILITY_ASSISTANT, // assistente de acessibilidade
    BRAILLE_READER, // leitor de braille

    // APOIO PEDAGÓGICO
    EDUCATIONAL_PSYCHOLOGIST, // psicólogo educacional
    EDUCATIONAL_COUNSELOR, // orientador educacional
    SOCIAL_WORKER, // assistente social
    PEDAGOGUE, // pedagogo

    // LABORATÓRIOS
    LABORATORY_TECHNICIAN, // técnico de laboratório
    LABORATORY_ASSISTANT, // assistente de laboratório

    // BIBLIOTECA
    LIBRARIAN, // bibliotecário
    LIBRARY_ASSISTANT, // assistente de biblioteca

    // SECRETARIA ACADÊMICA
    ACADEMIC_SECRETARY, // secretária acadêmica
    SECRETARIAL_ASSISTANT, // assistente de secretaria

    // TECNOLOGIA DA INFORMAÇÃO
    IT_ANALYST, // analista de TI
    IT_TECHNICIAN, // técnico de TI
    IT_COORDINATOR, // coordenador de TI

    // RECURSOS HUMANOS
    HR_ANALYST, // analista de RH
    HR_ASSISTANT, // assistente de RH
    HR_COORDINATOR, // coordenador de RH

    // FINANCEIRO
    FINANCIAL_ANALYST, // analista financeiro
    FINANCIAL_ASSISTANT, // assistente financeiro
    FINANCIAL_COORDINATOR, // coordenador financeiro

    // ADMINISTRATIVO GERAL
    ADMINISTRATIVE_TECHNICIAN, // técnico administrativo
    ADMINISTRATIVE_ASSISTANT, // assistente administrativo
    ADMINISTRATIVE_ANALYST, // analista administrativo
    ADMINISTRATIVE_COORDINATOR, // coordenador administrativo
    ADMINISTRATIVE_MANAGER, // gerente administrativo

    // INFRAESTRUTURA
    MAINTENANCE_TECHNICIAN, // técnico de manutenção
    CLEANING_SUPERVISOR, // supervisor de limpeza
    SECURITY_GUARD // segurança
}
