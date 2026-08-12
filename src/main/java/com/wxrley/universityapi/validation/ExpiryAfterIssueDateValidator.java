package com.wxrley.universityapi.validation;

import com.wxrley.universityapi.dto.request.StudentCardRequestDTO;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validador da constraint {@link ExpiryAfterIssueDate}: confirma que a validade da carteira é posterior à
 * emissão.
 */
public class ExpiryAfterIssueDateValidator
        implements ConstraintValidator<ExpiryAfterIssueDate, StudentCardRequestDTO> {

    @Override
    public boolean isValid(StudentCardRequestDTO dto, ConstraintValidatorContext context) {
        // Datas ausentes ficam a cargo do @NotNull de cada campo; aqui só comparamos quando ambas existem.
        if (dto == null || dto.getIssueDate() == null || dto.getExpiryDate() == null) {
            return true;
        }
        if (dto.getExpiryDate().isAfter(dto.getIssueDate())) {
            return true;
        }
        // Prende a violação no campo expiryDate (e não no objeto): o erro sai com a chave "expiryDate",
        // no mesmo formato "campo: mensagem" das demais violações de campo do DTO.
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("expiryDate")
                .addConstraintViolation();
        return false;
    }
}
