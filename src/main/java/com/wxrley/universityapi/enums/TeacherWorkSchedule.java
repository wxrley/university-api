package com.wxrley.universityapi.enums;

/**
 * Regime de trabalho de um professor: {@link #TWENTY_HOURS}, {@link #FORTY_HOURS} ou
 * {@link #EXCLUSIVE_DEDICATION}.
 *
 * Persistido como texto ({@code @Enumerated(EnumType.STRING)} em {@code Teacher.workSchedule}).
 */
public enum TeacherWorkSchedule {

    TWENTY_HOURS,          // vinte horas
    FORTY_HOURS,           // quarenta horas
    EXCLUSIVE_DEDICATION   // dedicação exclusiva
}
