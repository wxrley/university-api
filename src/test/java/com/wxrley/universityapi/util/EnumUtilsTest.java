package com.wxrley.universityapi.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Cobre o utilitário EnumUtils.
 *
 * Métodos com múltiplos pares (input, expected) testando o mesmo comportamento
 * — removeAccents, normalizeEnumValue, parse feliz — são escritos como
 * {@code @ParameterizedTest + @MethodSource}. Cada caso vira um sub-teste isolado:
 * uma falha não aborta os demais e o relatório do JUnit exibe o input que falhou
 * no nome (configurado via {@code name = "[{index}] ..."}).
 *
 * @MethodSource é preferido sobre @CsvSource porque os inputs incluem acentos e
 * whitespace nas bordas (ex: "  EXCLUSIVE  DEDICATION  "). Passar valores via
 * {@code Stream<Arguments>} é tipo-safe e evita o encoding CSV e seu quoting
 * com aspas simples.
 *
 * Métodos com cenário único (removeAccents(null), getAllValuesAsString) seguem
 * como {@code @Test} simples — um caso, várias afirmações complementares no
 * padrão Arrange-Act-Assert.
 */
class EnumUtilsTest {

    private enum TestEnum {
        SIMPLE_VALUE,
        EXCLUSIVE_DEDICATION
    }

    /**
     * Strings com diacríticos (acento agudo, trema, til, cedilha) que devem
     * voltar em ASCII puro após a normalização Unicode NFD + remoção de
     * combining marks.
     */
    static Stream<Arguments> removeAccentsCases() {
        return Stream.of(
                Arguments.of("café",     "cafe"),
                Arguments.of("naïve",    "naive"),
                Arguments.of("jalapeño", "jalapeno"),
                Arguments.of("façade",   "facade")
        );
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" → \"{1}\"")
    @MethodSource("removeAccentsCases")
    void removeAccents_ShouldRemoveAccents(String input, String expected) {
        assertEquals(expected, EnumUtils.removeAccents(input));
    }

    @Test
    void removeAccents_ShouldReturnEmptyString_WhenNull() {
        assertEquals("", EnumUtils.removeAccents(null));
    }

    /**
     * Combinações de separadores (espaço, hífen, espaço-hífen-espaço, espaços
     * múltiplos) e acentos que devem colapsar para o mesmo nome de constante.
     * O caso "exclusive - dedication" cobre regressão de bug histórico em que a
     * sequência espaço-hífen-espaço produzia underscore triplo.
     */
    static Stream<Arguments> normalizeEnumValueCases() {
        return Stream.of(
                Arguments.of("exclusive dedication",      "EXCLUSIVE_DEDICATION"),
                Arguments.of("exclusive-dedication",      "EXCLUSIVE_DEDICATION"),
                Arguments.of("exclusive - dedication",    "EXCLUSIVE_DEDICATION"),
                Arguments.of("  EXCLUSIVE  DEDICATION  ", "EXCLUSIVE_DEDICATION"),
                Arguments.of("café résumé",               "CAFE_RESUME"),
                Arguments.of("simple value",              "SIMPLE_VALUE")
        );
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" → \"{1}\"")
    @MethodSource("normalizeEnumValueCases")
    void normalizeEnumValue_ShouldNormalizeCorrectly(String input, String expected) {
        assertEquals(expected, EnumUtils.normalizeEnumValue(input));
    }

    /**
     * Entradas consideradas vazias por convenção (null, string vazia, somente
     * whitespace) retornam "" sem lançar exceção. Quem decide o tratamento é o
     * caller — parse() não casa esse "" com constante nenhuma e devolve null.
     */
    static Stream<Arguments> blankInputCases() {
        return Stream.of(
                Arguments.of((String) null),
                Arguments.of(""),
                Arguments.of("   ")
        );
    }

    @ParameterizedTest(name = "[{index}] input=\"{0}\"")
    @MethodSource("blankInputCases")
    void normalizeEnumValue_ShouldReturnEmptyString_WhenNullOrBlank(String input) {
        assertEquals("", EnumUtils.normalizeEnumValue(input));
    }

    @Test
    void normalizeEnumValue_ShouldTrimUnicodeWhitespaceEdges_IncludingNbsp() {
        String nbsp = String.valueOf((char) 0x00A0);
        assertEquals("SIMPLE_VALUE", EnumUtils.normalizeEnumValue(nbsp + "simple value" + nbsp));
    }

    @Test
    void getAllValuesAsString_ShouldReturnCommaSeparatedValues() {
        String result = EnumUtils.getAllValuesAsString(TestEnum.class);
        assertEquals("SIMPLE_VALUE, EXCLUSIVE_DEDICATION", result);
    }

    /**
     * Variações sintáticas (case, separador) de um mesmo valor canônico que
     * devem ser aceitas pela normalização interna do parse.
     */
    static Stream<Arguments> validParseCases() {
        return Stream.of(
                Arguments.of("SIMPLE_VALUE", TestEnum.SIMPLE_VALUE),
                Arguments.of("simple_value", TestEnum.SIMPLE_VALUE),
                Arguments.of("simple value", TestEnum.SIMPLE_VALUE)
        );
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" → {1}")
    @MethodSource("validParseCases")
    void parse_ShouldReturnEnum_WhenValueIsValid(String input, TestEnum expected) {
        assertEquals(expected, EnumUtils.parse(input, TestEnum.class));
    }

    @Test
    void parse_ShouldReturnEnum_WhenValueHasMixedCaseAndSeparators() {
        assertEquals(TestEnum.EXCLUSIVE_DEDICATION, EnumUtils.parse("exclusive dedication", TestEnum.class));
        assertEquals(TestEnum.EXCLUSIVE_DEDICATION, EnumUtils.parse("  Exclusive - Dedication  ", TestEnum.class));
    }

    @ParameterizedTest(name = "[{index}] input=\"{0}\"")
    @NullSource
    @ValueSource(strings = {"", "   ", "INVALID"})
    void parse_ShouldReturnNull_WhenNoConstantMatches(String input) {
        // Não corresponder é resultado, não exceção: quem decide o que fazer com isso é o
        // ValueOfEnumValidator, que o transforma na violação que o Bean Validation acumula com as demais.
        assertNull(EnumUtils.parse(input, TestEnum.class));
    }
}
