package com.wxrley.universityapi.enums;

/**
 * Titulação acadêmica de um professor, da {@link #BACHELOR} ao {@link #POSTDOCTORATE}.
 *
 * Persistida como texto ({@code @Enumerated(EnumType.STRING)} em {@code Teacher.academicDegree}).
 */
public enum TeacherAcademicDegree {

    BACHELOR,        // graduação
    SPECIALIZATION,  // especialização
    MASTER,          // mestrado
    DOCTORATE,       // doutorado
    POSTDOCTORATE    // pós-doutorado
}
