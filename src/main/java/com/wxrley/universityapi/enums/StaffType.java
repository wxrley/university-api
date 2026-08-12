package com.wxrley.universityapi.enums;

/**
 * Categoria de um membro do quadro: {@link #TEACHER} ou {@link #EMPLOYEE}.
 *
 * Existe para o cliente saber a que recurso o chefe de um departamento pertence — {@code /teachers/{id}}
 * ou {@code /employees/{id}} —, já que a FK {@code head_id} aponta para o supertipo {@code Staff} e o
 * {@code DepartmentResponseDTO} sozinho não revelava o subtipo.
 *
 * Diferente dos demais enums do pacote, este não é persistido: não há coluna {@code staff_type}, porque a
 * categoria é derivada de qual tabela filha da herança JOINED tem a linha. O cliente também nunca o
 * envia — nas requisições o chefe é informado só pelo {@code headId} —, então ele é o único que não
 * aparece em DTO de entrada nem precisa de {@code @ValueOfEnum}.
 */
public enum StaffType {

    TEACHER,   // professor
    EMPLOYEE   // funcionário
}
