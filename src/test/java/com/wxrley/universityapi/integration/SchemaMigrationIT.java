package com.wxrley.universityapi.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Confirma que o baseline do Flyway (V1) é aplicado no PostgreSQL real e que o schema migrado contém
 * elementos que o Hibernate validate NÃO checa.
 *
 * A paridade de tabelas/colunas/tipos com as entidades já é provada pelo próprio carregamento do
 * contexto (o perfil "it" usa ddl-auto=validate; uma divergência faria o boot falhar). Por isso este
 * teste acrescenta o que o boot não cobre: (1) que a V1 consta aplicada com sucesso no histórico do
 * Flyway e (2) que uma ação a qual o validate é cego — o ON DELETE CASCADE da FK
 * fk_teacher_employee_teacher — de fato existe no schema migrado, fechando a lacuna de que o validate
 * aprovaria o boot mesmo que a V1 não tivesse criado tais ações.
 */
class SchemaMigrationIT extends AbstractPostgresIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void baselineMigration_ShouldBeRecordedAsApplied() {
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = true",
                Integer.class);

        assertEquals(1, applied);
    }

    @Test
    void migratedSchema_ShouldContainConstraint_ThatValidateDoesNotCheck() {
        // O validate do Hibernate não verifica ações ON DELETE de FK; consultar o catálogo prova que a V1
        // criou o ON DELETE CASCADE da join table M2M (deletar um participante apaga suas associações).
        Integer cascadeFk = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.referential_constraints "
                        + "WHERE constraint_name = 'fk_teacher_employee_teacher' AND delete_rule = 'CASCADE'",
                Integer.class);

        assertEquals(1, cascadeFk);
    }

    @Test
    void migratedSchema_ShouldContainIndex_ThatValidateDoesNotCheck() {
        // O validate do Hibernate não verifica índices; consultar o catálogo prova que a V1 criou o índice
        // do lado reverso (employee_id) da join table M2M, que acelera as buscas por employee e o ON DELETE
        // CASCADE ao deletar um employee.
        Integer indexes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE indexname = 'idx_teacher_employee_employee_id'",
                Integer.class);

        assertEquals(1, indexes);
    }

    @Test
    void migratedSchema_ShouldContainStudentEmployeeReverseIndex_ThatValidateDoesNotCheck() {
        // Espelha o teste acima para a outra join table M2M: o índice reverso student_employee.employee_id,
        // também invisível ao validate, que acelera as buscas por employee e o ON DELETE CASCADE.
        Integer indexes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE indexname = 'idx_student_employee_employee_id'",
                Integer.class);

        assertEquals(1, indexes);
    }
}
