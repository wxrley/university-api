package com.wxrley.universityapi.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Wrapper genérico de paginação retornado por todos os endpoints de listagem.
 *
 * Espelha os campos essenciais de {@link Page} do Spring Data sem expor a
 * estrutura {@code _embedded}/{@code _links} do Spring HATEOAS — o cliente
 * recebe um envelope simples com a lista de DTOs já convertidos pelo Mapper
 * mais os metadados de paginação.
 *
 * Imutável após construção: campos privados, sem setters, sem construtor
 * sem argumentos. Diferente dos demais {@code *ResponseDTO} do projeto, que
 * mantêm setters por exigência do MapStruct — {@code PageResponseDTO} não é
 * mapeado, é construído via {@link #from(Page, Function)} nos services ou direto
 * via construtor 7-arg em fixtures de testes de controller. Não há
 * desserialização Jackson dentro do projeto.
 *
 * Construção típica em service:
 * {@snippet :
 * Page<Entity> page = repository.findAll(pageable);
 * return PageResponseDTO.from(page, mapper::toResponseDTO);
 * }
 *
 * @param <T> tipo do DTO contido na lista de {@code content}
 */
@Schema(description = "Generic paginated response — encapsulates a page of results with pagination metadata")
public class PageResponseDTO<T> {

    @Schema(description = "List of items in the current page")
    private final List<T> content;

    @Schema(description = "Current page index (0-based)", examples = {"0"})
    private final int page;

    @Schema(description = "Maximum page size (requested amount, not necessarily equal to content.size())", examples = {"20"})
    private final int size;

    @Schema(description = "Total number of elements across all pages", examples = {"1"})
    private final long totalElements;

    @Schema(description = "Total number of available pages", examples = {"1"})
    private final int totalPages;

    // Sem examples, ao contrário dos campos numéricos acima: o swagger-core converte o literal da anotação
    // para o tipo do campo em número, mas não em boolean — examples = {"true"} chega ao contrato como a
    // string "true" num campo declarado boolean. Um exemplo de tipo errado engana mais do que a ausência.
    @Schema(description = "Indicates whether the current page is the first one")
    private final boolean first;

    @Schema(description = "Indicates whether the current page is the last one")
    private final boolean last;

    /**
     * Construtor invocado pelo factory {@link #from(Page, List)} nos services
     * e diretamente em fixtures de testes de controller. Ordem dos parâmetros
     * é a mesma da declaração dos campos para facilitar leitura.
     */
    public PageResponseDTO(List<T> content, int page, int size, long totalElements, int totalPages, boolean first, boolean last) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.first = first;
        this.last = last;
    }

    /**
     * Factory — converte {@link Page} do Spring Data em {@code PageResponseDTO}.
     * Extrai metadados de paginação do {@code Page} e combina com a lista de
     * DTOs já convertidos pelo Mapper. Chamado por todos os Services após
     * mapear as entidades para ResponseDTOs.
     *
     * @param page    resultado paginado do Repository (origem dos metadados)
     * @param content lista de DTOs já convertidos pelo Mapper (substitui as
     *                entidades originais do {@code page})
     * @return {@code PageResponseDTO} com metadados do {@code page} e o
     *         {@code content} fornecido
     */
    public static <T> PageResponseDTO<T> from(Page<?> page, List<T> content) {
        return new PageResponseDTO<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    /**
     * Factory — pagina e mapeia numa só etapa: aplica {@code mapper} a cada elemento do {@link Page} e
     * delega ao {@link #from(Page, List)}. Evita repetir o bloco
     * {@code page.getContent().stream().map(...).toList()} em cada service.
     *
     * @param page   resultado paginado do Repository (origem dos metadados e dos elementos)
     * @param mapper converte cada entidade no DTO correspondente (tipicamente {@code algumMapper::toResponseDTO})
     * @param <E>    tipo da entidade contida no {@code page}
     * @return {@code PageResponseDTO} com os metadados do {@code page} e o conteúdo já convertido
     */
    public static <E, T> PageResponseDTO<T> from(Page<E> page, Function<? super E, ? extends T> mapper) {
        return from(page, page.getContent().stream().<T>map(mapper).toList());
    }

    public List<T> getContent() {
        return content;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public boolean isFirst() {
        return first;
    }

    public boolean isLast() {
        return last;
    }
}
