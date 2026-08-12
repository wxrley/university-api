package com.wxrley.universityapi.dto.mapper;

import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.model.User;
import org.mapstruct.Mapper;

/**
 * Mapper MapStruct de {@link User} para o {@code UserResponseDTO}.
 *
 * Mapeamento só de saída: a entidade nunca é montada a partir do payload por aqui (o {@code UserService}
 * cria/atualiza o {@code User} à mão, tratando hash de senha e papel), e o {@code password} fica de fora da
 * resposta porque não existe no DTO.
 */
@Mapper(config = CentralMapperConfig.class)
public interface UserMapper {

    UserResponseDTO toResponseDTO(User entity);
}
