package com.wxrley.universityapi.config;

import com.wxrley.universityapi.validation.ValueOfEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.metadata.PropertyDescriptor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prende a regra que mantém os erros de enum acumuláveis: nos {@code *RequestDTO}, um campo de enum é
 * declarado como {@code String} e validado por {@code @ValueOfEnum}.
 *
 * Sem esta rede, os dois modos de esquecimento passam calados. Declarar o enum direto devolve o campo ao
 * Jackson, que recusa o payload durante a desserialização e aborta no primeiro problema — o cliente volta a
 * receber um erro por vez, e a suíte segue verde porque nenhum teste de rota cobre a combinação. Declarar
 * {@code String} sem a constraint é pior: nada valida o texto, o mapper não encontra constante alguma,
 * grava {@code null} e quem recusa é o {@code NOT NULL} da coluna, já dentro da transação e com uma
 * mensagem que não nomeia o campo.
 *
 * A varredura é por pacote, e não por uma lista de classes: uma lista precisaria ser lembrada justamente
 * por quem esqueceu a anotação. As constraints são lidas pela API de metadados da Jakarta Validation
 * ({@code Validator#getConstraintsForClass}), não por reflexão sobre as anotações do campo — é ela que
 * enxerga constraints herdadas e compostas, e é a via que a própria especificação define para a pergunta
 * "que constraints este campo tem".
 *
 * O marcador de que um {@code String} representa um enum é o {@code implementation} do {@code @Schema}, o
 * mesmo que faz o contrato OpenAPI publicar {@code enum: [...]} sem repetir os valores à mão.
 */
class EnumFieldConstraintTest {

    private static final String REQUEST_DTO_PACKAGE = "com.wxrley.universityapi.dto.request";

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void requestDTOs_ShouldNotDeclareEnumFieldsDirectly() {
        List<String> offenders = new ArrayList<>();

        for (Class<?> dto : requestDTOs()) {
            for (Field field : dto.getDeclaredFields()) {
                if (field.getType().isEnum()) {
                    offenders.add(dto.getSimpleName() + "." + field.getName()
                            + " (" + field.getType().getSimpleName() + ")");
                }
            }
        }

        assertTrue(offenders.isEmpty(),
                "Campo de enum declarado direto no request — o Jackson recusaria o payload na desserialização e "
                        + "esconderia os erros dos outros campos. Use String + @ValueOfEnum: " + offenders);
    }

    @Test
    void everyEnumBackedField_ShouldCarryValueOfEnum() {
        List<String> checked = new ArrayList<>();

        for (Class<?> dto : requestDTOs()) {
            for (Field field : dto.getDeclaredFields()) {
                Class<?> backingEnum = backingEnumOf(field);
                if (backingEnum == null) {
                    continue;
                }
                checked.add(dto.getSimpleName() + "." + field.getName());

                PropertyDescriptor property = validator.getConstraintsForClass(dto)
                        .getConstraintsForProperty(field.getName());
                assertNotNull(property, dto.getSimpleName() + "." + field.getName() + " não tem constraint alguma");

                ValueOfEnum constraint = property.getConstraintDescriptors().stream()
                        .map(descriptor -> descriptor.getAnnotation())
                        .filter(ValueOfEnum.class::isInstance)
                        .map(ValueOfEnum.class::cast)
                        .findFirst()
                        .orElse(null);

                assertNotNull(constraint, dto.getSimpleName() + "." + field.getName()
                        + " diz representar " + backingEnum.getSimpleName() + " no @Schema, mas não tem @ValueOfEnum");
                org.junit.jupiter.api.Assertions.assertEquals(backingEnum, constraint.enumClass(),
                        dto.getSimpleName() + "." + field.getName() + ": o enum do @Schema e o do @ValueOfEnum divergem");
            }
        }

        assertFalse(checked.isEmpty(), "Nenhum campo de enum encontrado — a varredura do pacote deixou de achá-los");
    }

    /** Os {@code *RequestDTO} do pacote, descobertos por varredura para que um DTO novo entre sozinho. */
    private static List<Class<?>> requestDTOs() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*RequestDTO")));

        List<Class<?>> classes = new ArrayList<>();
        scanner.findCandidateComponents(REQUEST_DTO_PACKAGE).forEach(definition -> {
            try {
                classes.add(Class.forName(definition.getBeanClassName()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });
        return classes;
    }

    /** O enum que um campo {@code String} representa, declarado no {@code implementation} do {@code @Schema}. */
    private static Class<?> backingEnumOf(Field field) {
        Schema schema = field.getAnnotation(Schema.class);
        if (schema == null || field.getType() != String.class || !schema.implementation().isEnum()) {
            return null;
        }
        return schema.implementation();
    }
}
