package com.wxrley.universityapi.util;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Teste unitário puro (JUnit 5, sem contexto Spring) de {@link PageableUtils}, o utilitário de ordenação
 * estável chamado por todos os services paginados.
 *
 * Cobre o contrato completo de {@code withStableSort}: sem sort → cópia ordenada ASC pelas propriedades
 * dadas, com página/tamanho preservados; com sort do cliente → a ordenação original preservada (inclusive a
 * direção) acrescida de {@code id} como desempate final; sort que já usa {@code id} → sem duplicata; unpaged
 * → a mesma instância, sem tocar em página/tamanho ({@code Unpaged} lança
 * {@code UnsupportedOperationException} em {@code getPageNumber}/{@code getPageSize}); múltiplas
 * propriedades preservam a ordem informada.
 */
class PageableUtilsTest {

    @Test
    void withStableSort_ShouldApplyAscendingDefault_WhenUnsorted() {
        Pageable unsorted = PageRequest.of(2, 15);

        Pageable result = PageableUtils.withStableSort(unsorted, "id");

        assertEquals(2, result.getPageNumber());
        assertEquals(15, result.getPageSize());
        assertEquals(Sort.by("id").ascending(), result.getSort());
    }

    @Test
    void withStableSort_ShouldAppendTiebreaker_WhenClientSortLacksId() {
        // Sort do cliente por coluna não única: sem o desempate, linhas de mesmo name podem se repetir
        // numa página e sumir de outra.
        Pageable sorted = PageRequest.of(3, 20, Sort.by(Sort.Direction.DESC, "name"));

        Pageable result = PageableUtils.withStableSort(sorted, "id");

        assertEquals(3, result.getPageNumber());
        assertEquals(20, result.getPageSize());
        assertEquals(Sort.by(Sort.Direction.DESC, "name").and(Sort.by("id").ascending()),
                result.getSort());
    }

    @Test
    void withStableSort_ShouldNotDuplicateTiebreaker_WhenClientAlreadySortsById() {
        Pageable sorted = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id"));

        Pageable result = PageableUtils.withStableSort(sorted, "name");

        assertEquals(Sort.by(Sort.Direction.DESC, "id"), result.getSort());
    }

    @Test
    void withStableSort_ShouldReturnSameInstance_WhenUnpaged() {
        Pageable unpaged = Pageable.unpaged();

        assertSame(unpaged, PageableUtils.withStableSort(unpaged, "id"));
    }

    @Test
    void withStableSort_ShouldPreservePropertyOrder_WhenMultipleDefaults() {
        // Caso real do UniversityService: ordena por name e desempata por id.
        Pageable result = PageableUtils.withStableSort(PageRequest.of(0, 20), "name", "id");

        assertEquals(Sort.by("name", "id").ascending(), result.getSort());
    }
}
