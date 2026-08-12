package com.wxrley.universityapi.dto.mapper;

import org.mapstruct.MapperConfig;
import org.mapstruct.ReportingPolicy;

/**
 * Configuração compartilhada por todos os mappers MapStruct, referenciada via
 * {@code @Mapper(config = CentralMapperConfig.class)}.
 *
 * Centraliza o {@code componentModel = "spring"} (cada mapper vira um bean gerenciado pelo Spring) e eleva o
 * {@code unmappedTargetPolicy} para {@link ReportingPolicy#ERROR}: um campo-alvo (de DTO ou de entidade) sem
 * fonte correspondente nem {@code @Mapping(ignore = true)} passa a quebrar o build em vez de ficar nulo em
 * silêncio — torna a evolução do boundary fail-fast (adicionar um campo sem fiá-lo falha o compile, em vez de
 * a API devolver, ou o banco persistir, um valor sempre nulo sem aviso).
 */
@MapperConfig(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CentralMapperConfig {
}
