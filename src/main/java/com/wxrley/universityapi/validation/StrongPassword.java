package com.wxrley.universityapi.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um campo String como senha forte. Constraint composta de Bean
 * Validation que agrega:
 *   - {@link Size}: entre 8 e 72 caracteres.
 *   - {@link Pattern}: pelo menos uma letra maiúscula, uma minúscula e um
 *       dígito. O {@code DOTALL} está ali para o {@code .+} final cobrir a
 *       string inteira mesmo com terminador de linha: sem ele, uma senha
 *       colada de arquivo ou de gerenciador (com {@code \n} no fim) reprovaria
 *       com a mensagem das três classes de caractere — que ela cumpre.
 *   - {@link StrongPasswordValidator} (validador próprio): no máximo 72 bytes
 *       em UTF-8.
 *
 * Por que o teto de 72: casa o limite do BCrypt ({@code BCryptPasswordEncoder}),
 * que rejeita senha acima de 72 bytes lançando IllegalArgumentException no
 * encode. O {@link Size} conta caracteres (feedback de UX,
 * exato para ASCII); o validador próprio impõe o limite real em bytes, que
 * caracteres multibyte podem exceder mesmo dentro dos 72 caracteres — sem ele,
 * a senha passaria na validação e o encode derrubaria o request com 500.
 *
 * Por que existe: centraliza a regra de força de senha em um único nome
 * semântico (alinhado ao vocabulário de OWASP ASVS V2.1 / NIST SP 800-63B),
 * em vez de {@code @Size + @Pattern} crus replicados em cada {@code RequestDTO}
 * — replicação abre espaço para drift entre create/update/register, inclusive
 * para senhas compostas exclusivamente de NBSP {@code U+00A0}, que escapam ao
 * {@code @NotBlank} e aqui são barradas pelo {@code @Pattern}.
 *
 * Mensagens de violação: sem {@code @ReportAsSingleViolation},
 * cada constraint interna reporta seu próprio erro — o cliente vê
 * "Password must be between 8 and 72 characters", "Password must
 * contain at least one uppercase letter, one lowercase letter and one
 * number" e/ou "Password must be at most 72 bytes" (a {@code message} desta
 * anotação, reportada pelo validador próprio) individualmente, dando feedback
 * granular para a UX.
 *
 * Não cobre nullability. {@code null} é considerado válido
 * (Bean Validation default). Quando senha é obrigatória, anotar com
 * {@code @NotBlank} adicional. Quando opcional (ex.: update parcial), basta o
 * {@code @StrongPassword}.
 *
 * Aplicada em {@code UserRequestDTO}, {@code UserUpdateRequestDTO} e
 * {@code AuthRegisterRequestDTO}. Auditoria de campos protegidos:
 * {@code grep -r "@StrongPassword"}.
 *
 * Convenções Bean Validation (delta vs {@code @PreserveWhitespace}):
 * {@code @Documented} e {@code @Target(PARAMETER)} são padrão da spec — a primeira
 * inclui a constraint na Javadoc gerada do campo; a segunda permite uso em
 * method-level validation. Mantidos por convenção, mesmo sem callsite atual.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Constraint(validatedBy = StrongPasswordValidator.class)
@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
@Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
        flags = {Pattern.Flag.DOTALL},
        message = "Password must contain at least one uppercase letter, one lowercase letter and one number")
public @interface StrongPassword {

    String message() default "Password must be at most 72 bytes";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}