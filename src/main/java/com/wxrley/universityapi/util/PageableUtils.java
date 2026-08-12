package com.wxrley.universityapi.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Utilitários de paginação compartilhados pelos services.
 */
public final class PageableUtils {

    // Desempate final da ordenação: chave única que toda entidade tem, herdada de BaseEntity.
    private static final String TIEBREAKER = "id";

    private PageableUtils() {
    }

    /**
     * Garante uma ordenação determinística para a página, venha o {@code sort} do cliente ou não. Sem um
     * critério único no fim, a ordem entre linhas empatadas fica a cargo do banco e pode variar de uma
     * requisição para outra, fazendo uma linha se repetir numa página e sumir de outra — risco que existe
     * tanto quando o cliente omite {@code sort} quanto quando ele ordena por coluna não única (nome, tipo,
     * data).
     *
     * Com {@code sort} na requisição, preserva a ordenação pedida; sem ele, ordena por
     * {@code defaultProperties} em ASC. Em ambos os caminhos acrescenta {@code id} ao fim, a menos que a
     * ordenação já o contenha. Um {@code Pageable} unpaged volta intacto.
     *
     * @param pageable o pageable da requisição
     * @param defaultProperties propriedades de ordenação padrão (ASC), aplicadas só quando não há sort
     * @return o {@code pageable} intacto se unpaged, ou uma cópia com a ordenação estável
     */
    public static Pageable withStableSort(Pageable pageable, String... defaultProperties) {
        // Unpaged não tem página/tamanho para reconstruir (getPageNumber/getPageSize lançam
        // UnsupportedOperationException em Unpaged) — devolvido intacto.
        if (pageable.isUnpaged()) {
            return pageable;
        }

        Sort sort = pageable.getSort().isSorted()
                ? pageable.getSort()
                : Sort.by(defaultProperties).ascending();

        if (sort.getOrderFor(TIEBREAKER) == null) {
            sort = sort.and(Sort.by(TIEBREAKER).ascending());
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
