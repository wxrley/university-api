package com.wxrley.universityapi.util;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Utilitários de conversão tolerante de String para enum nos payloads da API.
 *
 * Ponto único de normalização (acentos, whitespace Unicode e hífens) para o qual delegam a constraint
 * {@code @ValueOfEnum}, que decide se o texto recebido é aceitável, e os mappers, que o convertem depois
 * de validado — ambos via {@link #parse}.
 */
public final class EnumUtils {

    // Pré-compilado — normalizeEnumValue() roda a cada validação de campo de enum (hot path).
    // UNICODE_CHARACTER_CLASS faz \s casar a propriedade Unicode \p{Whitespace} (incl. NBSP).
    private static final Pattern WHITESPACE_OR_HYPHEN = Pattern.compile("[\\s-]+", Pattern.UNICODE_CHARACTER_CLASS);

    // Trim de bordas Unicode-aware. Diferente de String.strip()/isBlank() (que usam
    // Character.isWhitespace() e não removem NBSP U+00A0), garante que valores com NBSP
    // nas bordas não virem underscore espúrio no colapso de WHITESPACE_OR_HYPHEN.
    private static final Pattern EDGE_WHITESPACE = Pattern.compile("^\\s+|\\s+$", Pattern.UNICODE_CHARACTER_CLASS);

    // Construtor privado — classe utilitária não deve ser instanciada
    private EnumUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Remove todos os acentos de uma string via normalização Unicode NFD.
     * Chamado por normalizeEnumValue() para que uma entrada acentuada ("café") case com a forma ASCII ("cafe").
     */
    public static String removeAccents(String text) {
        if (text == null) {
            return "";
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{M}", "");
    }

    /**
     * Normaliza string para comparação com enum.
     * Remove acentos, converte para maiúsculo de forma independente de locale
     * (Locale.ROOT — evita o "i" sem ponto do locale turco, que faria "public"
     * não casar com PUBLIC), remove whitespace Unicode nas bordas (incluindo NBSP,
     * que String.strip() não cobre) e colapsa sequências de espaços e hífens em um
     * único underscore.
     * Exemplo: "exclusive - dedication" → "EXCLUSIVE_DEDICATION"
     *
     * Chamado por parse() antes de comparar com os valores do enum.
     */
    public static String normalizeEnumValue(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String prepared = EDGE_WHITESPACE.matcher(
                removeAccents(value).toUpperCase(Locale.ROOT)).replaceAll("");
        return WHITESPACE_OR_HYPHEN.matcher(prepared).replaceAll("_");
    }

    /**
     * Retorna todos os valores de um enum como String separados por vírgula.
     * Chamado pelo ValueOfEnumValidator para montar a mensagem de erro com os valores aceitos.
     * Exemplo: "PUBLIC, PRIVATE"
     */
    public static String getAllValuesAsString(Class<? extends Enum<?>> enumClass) {
        return Arrays.stream(enumClass.getEnumConstants())
                .map(Enum::name)
                .collect(Collectors.joining(", "));
    }

    /**
     * Converte a string na constante correspondente, ou devolve {@code null} quando nenhuma casa.
     *
     * A ausência de correspondência é um resultado, não uma exceção: quem chama são os mappers e o
     * {@code UserService}, que convertem um valor já aprovado pelo {@code @ValueOfEnum}. Aplica a mesma
     * normalização de {@link #normalizeEnumValue}, então "public" e "exclusive - dedication" casam com
     * as constantes.
     *
     * @param value valor recebido, em qualquer das variações que a normalização aceita
     * @param enumClass classe do enum alvo
     * @param <E> tipo do enum alvo
     * @return a constante correspondente, ou {@code null} se o valor for nulo, vazio ou desconhecido
     */
    public static <E extends Enum<E>> E parse(String value, Class<E> enumClass) {
        return enumClass.cast(find(value, enumClass));
    }

    /**
     * Testa se o texto corresponde a alguma constante do enum, sem devolvê-la.
     *
     * Existe para o {@code ValueOfEnumValidator}, que só precisa da resposta sim/não e recebe a classe como
     * {@code Class<? extends Enum<?>>} — o curinga que a anotação declara não satisfaz o {@code E extends
     * Enum<E>} exigido por {@link #parse}. Chamar a busca por aqui evita tanto um cast quanto uma segunda
     * cópia da regra de correspondência dentro do validador.
     *
     * @param value valor recebido, em qualquer das variações que a normalização aceita
     * @param enumClass classe do enum alvo
     * @return {@code true} se alguma constante corresponder
     */
    public static boolean matches(String value, Class<? extends Enum<?>> enumClass) {
        return find(value, enumClass) != null;
    }

    // Busca única que sustenta parse e matches: normaliza o texto e o compara com o nome de cada constante.
    // Devolve Enum<?> porque o curinga é o denominador comum dos dois; parse recupera o tipo exato com
    // Class.cast, que também absorve o null desta linha sem exigir tratamento à parte.
    private static Enum<?> find(String value, Class<? extends Enum<?>> enumClass) {
        String normalized = normalizeEnumValue(value);

        for (Enum<?> constant : enumClass.getEnumConstants()) {
            if (constant.name().equals(normalized)) {
                return constant;
            }
        }
        return null;
    }
}
