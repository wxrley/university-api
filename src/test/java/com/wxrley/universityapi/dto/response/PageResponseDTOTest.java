package com.wxrley.universityapi.dto.response;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cobre o factory {@link PageResponseDTO#from(Page, List)} e o construtor
 * 7-arg — os dois caminhos de construção do DTO em produção.
 *
 * Estratégia: unit puro com {@link PageImpl} do Spring Data — coerente com
 * {@code EnumUtilsTest} e {@code StrongPasswordTest}. Não precisa de Spring
 * context, slice ou mocks: {@code PageResponseDTO} é POJO sem dependências de
 * runtime.
 *
 * Casos cobertos: página única, página vazia, página intermediária, última
 * página de várias, e contrato do construtor 7-arg.
 */
class PageResponseDTOTest {

    @Test
    void from_ShouldCopyMetadata_WhenPageIsSingleAndFull() {
        List<String> content = List.of("USP", "UNICAMP", "UNESP");
        Page<String> page = new PageImpl<>(content, PageRequest.of(0, 10), 3);

        PageResponseDTO<String> result = PageResponseDTO.from(page, content);

        assertEquals(content, result.getContent());
        assertEquals(0, result.getPage());
        assertEquals(10, result.getSize());
        assertEquals(3, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());
    }

    @Test
    void from_ShouldKeepRequestedSize_WhenPageIsEmpty() {
        // Page vazio mas com PageRequest(size=10): size do response = 10, content = []
        // Documenta que size é o tamanho solicitado ao Pageable, não content.size().
        Pageable pageable = PageRequest.of(0, 10);
        Page<String> page = new PageImpl<>(Collections.emptyList(), pageable, 0);

        PageResponseDTO<String> result = PageResponseDTO.from(page, Collections.emptyList());

        assertTrue(result.getContent().isEmpty());
        assertEquals(0, result.getPage());
        assertEquals(10, result.getSize());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());
    }

    @Test
    void from_ShouldFlagMiddlePage_WhenNotFirstNorLast() {
        // 25 elementos, size 10 → 3 páginas (0, 1, 2). Página 1 não é first nem last.
        List<String> content = List.of("UFRJ", "UFMG", "UFRGS", "UFSC", "UFPR",
                "UFPE", "UFC", "UFBA", "UFF", "UFRN");
        Page<String> page = new PageImpl<>(content, PageRequest.of(1, 10), 25);

        PageResponseDTO<String> result = PageResponseDTO.from(page, content);

        assertEquals(1, result.getPage());
        assertEquals(25, result.getTotalElements());
        assertEquals(3, result.getTotalPages());
        assertFalse(result.isFirst());
        assertFalse(result.isLast());
    }

    @Test
    void from_ShouldFlagLast_WhenOnFinalPageOfMany() {
        // 25 elementos, size 10 → última página (índice 2) tem 5 elementos.
        List<String> content = List.of("UNB", "UFG", "UFES", "UFPB", "UFPI");
        Page<String> page = new PageImpl<>(content, PageRequest.of(2, 10), 25);

        PageResponseDTO<String> result = PageResponseDTO.from(page, content);

        assertEquals(2, result.getPage());
        assertEquals(3, result.getTotalPages());
        assertFalse(result.isFirst());
        assertTrue(result.isLast());
    }

    @Test
    void from_ShouldExposeContentReferenceWithoutCopying() {
        // Documenta o contrato atual: content não é copiado defensivamente.
        // Migração futura para imutabilidade (record + List.copyOf) deve atualizar este teste.
        List<String> content = List.of("USP");
        Page<String> page = new PageImpl<>(content, PageRequest.of(0, 10), 1);

        PageResponseDTO<String> result = PageResponseDTO.from(page, content);

        assertSame(content, result.getContent(),
                "from() should expose the same reference of the passed list (without defensive copy)");
    }

    @Test
    void constructor_ShouldPopulateAllFields() {
        // Caminho usado em fixtures de controller test (new PageResponseDTO<>(...)).
        List<Integer> content = List.of(1, 2, 3);

        PageResponseDTO<Integer> dto = new PageResponseDTO<>(content, 4, 20, 100L, 5, false, true);

        assertEquals(content, dto.getContent());
        assertEquals(4, dto.getPage());
        assertEquals(20, dto.getSize());
        assertEquals(100L, dto.getTotalElements());
        assertEquals(5, dto.getTotalPages());
        assertFalse(dto.isFirst());
        assertTrue(dto.isLast());
    }
}
