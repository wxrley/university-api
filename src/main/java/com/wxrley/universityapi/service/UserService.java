package com.wxrley.universityapi.service;

import com.wxrley.universityapi.dto.mapper.UserMapper;
import com.wxrley.universityapi.dto.request.UserRequestDTO;
import com.wxrley.universityapi.dto.request.UserUpdateRequestDTO;
import com.wxrley.universityapi.dto.response.PageResponseDTO;
import com.wxrley.universityapi.dto.response.UserResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.exception.ConflictException;
import com.wxrley.universityapi.exception.ResourceNotFoundException;
import com.wxrley.universityapi.exception.ValidationErrors;
import com.wxrley.universityapi.model.User;
import com.wxrley.universityapi.repository.UserRepository;
import com.wxrley.universityapi.util.EnumUtils;
import com.wxrley.universityapi.util.ETagUtils;
import com.wxrley.universityapi.util.PageableUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Serviço de aplicação dos usuários (CRUD) e ponte de autenticação do Spring Security.
 *
 * Implementa {@link UserDetailsService}: carrega o principal por username durante a autenticação. Valida a
 * unicidade do username antes de gravar e impõe a invariante "≥1 admin" — delete() e
 * update() recusam remover ou rebaixar o último ADMIN (ver isLastAdmin).
 */
@Service
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    /**
     * Carrega o usuário pelo username para o Spring Security (contrato de {@link UserDetailsService}).
     *
     * @param username login do usuário a autenticar
     * @return o {@link UserDetails} correspondente (a própria entidade {@code User})
     * @throws UsernameNotFoundException se não existir usuário com esse username
     */
    @Transactional(readOnly = true)
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User with username " + username + " not found"));
    }

    /**
     * Lista usuários de forma paginada, ordenando por {@code username} quando o {@link Pageable} não traz ordenação.
     *
     * @param pageable página e ordenação da requisição
     * @return a página de usuários no envelope {@link PageResponseDTO}
     */
    @Transactional(readOnly = true)
    public PageResponseDTO<UserResponseDTO> findAll(Pageable pageable) {
        pageable = PageableUtils.withStableSort(pageable, "username");
        Page<User> page = userRepository.findAll(pageable);

        return PageResponseDTO.from(page, userMapper::toResponseDTO);
    }

    /**
     * Busca um usuário pelo id.
     *
     * @param id identificador do usuário
     * @return o usuário encontrado, com a versão para o {@code ETag}
     * @throws ResourceNotFoundException se não existir usuário com esse id
     */
    @Transactional(readOnly = true)
    public Versioned<UserResponseDTO> findById(UUID id) {
        User entity = userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));
        return new Versioned<>(userMapper.toResponseDTO(entity), entity.getVersion());
    }

    /**
     * Cria um usuário com papel arbitrário (uso administrativo): valida a unicidade do username e grava a
     * senha com hash BCrypt.
     *
     * @param dto dados do usuário a criar (username, senha e papel)
     * @return o usuário criado, com a versão para o {@code ETag}
     * @throws com.wxrley.universityapi.exception.ValidationException se o username já estiver cadastrado
     */
    @Transactional
    public Versioned<UserResponseDTO> create(UserRequestDTO dto) {
        validateUniqueness(dto.getUsername());

        User entity = new User();
        entity.setUsername(dto.getUsername());
        entity.setRole(EnumUtils.parse(dto.getRole(), UserRole.class));
        entity.setPassword(passwordEncoder.encode(dto.getPassword()));

        User savedEntity = userRepository.save(entity);
        return new Versioned<>(userMapper.toResponseDTO(savedEntity), savedEntity.getVersion());
    }

    /**
     * Atualiza um usuário: revalida a unicidade do username, protege a invariante "≥1 admin" e, se uma nova
     * senha for informada, regrava o hash e incrementa a versão de credencial (revogando os tokens em aberto).
     *
     * @param id identificador do usuário a atualizar
     * @param dto novos dados do usuário; senha opcional (ausente mantém a atual)
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @return o usuário atualizado
     * @throws ResourceNotFoundException se não existir usuário com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o usuário já não estiver na versão informada
     * @throws com.wxrley.universityapi.exception.ValidationException se o novo username já pertencer a outro usuário
     * @throws ConflictException se a alteração rebaixaria o último administrador
     */
    @Transactional
    public UserResponseDTO update(UUID id, UserUpdateRequestDTO dto, String ifMatch) {
        User entity = userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));

        ETagUtils.requireMatch(entity, ifMatch);

        validateUniquenessForUpdate(id, dto.getUsername());

        // O papel chega como texto e é convertido uma vez: a invariante "≥1 admin" compara constantes, não
        // strings, e assim "admin" e "ADMIN" contam como o mesmo papel na checagem e na gravação.
        UserRole role = EnumUtils.parse(dto.getRole(), UserRole.class);
        if (role != UserRole.ADMIN && isLastAdmin(entity)) {
            throw new ConflictException("Cannot demote the last administrator of the system");
        }

        entity.setUsername(dto.getUsername());
        entity.setRole(role);

        // Password opcional no update — só atualiza se vier no payload.
        // Força/blank validados pelo @StrongPassword no DTO.
        if (dto.getPassword() != null) {
            entity.setPassword(passwordEncoder.encode(dto.getPassword()));
            // Trocar a senha incrementa a versão de credencial: revoga os tokens JWT emitidos antes.
            entity.setTokenVersion(entity.getTokenVersion() + 1);
        }

        User updatedEntity = userRepository.save(entity);
        return userMapper.toResponseDTO(updatedEntity);
    }

    /**
     * Remove um usuário pelo id, respeitando a invariante "≥1 admin".
     *
     * @param id identificador do usuário a remover
     * @param ifMatch entity tag que o cliente leu, vindo do header {@code If-Match}
     * @throws ResourceNotFoundException se não existir usuário com esse id
     * @throws com.wxrley.universityapi.exception.PreconditionFailedException se o usuário já não estiver na versão informada
     * @throws ConflictException se a remoção deixaria o sistema sem administrador
     */
    @Transactional
    public void delete(UUID id, String ifMatch) {
        User entity = userRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));

        ETagUtils.requireMatch(entity, ifMatch);

        if (isLastAdmin(entity)) {
            throw new ConflictException("Cannot remove the last administrator of the system");
        }

        userRepository.delete(entity);
    }

    /**
     * Valida unicidade do username antes de salvar no banco.
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniqueness(String username) {
        new ValidationErrors()
                .addIf(userRepository.existsByUsername(username),
                        "username: Username already registered in the system")
                .throwIfAny();
    }

    /**
     * Valida unicidade no update, excluindo o próprio registro via existsByUsernameAndIdNot().
     *
     * Checagem prévia, não garantia: a race condition entre ela e a gravação é rejeitada pela constraint unique do
     * banco e capturada no GlobalExceptionHandler.
     */
    private void validateUniquenessForUpdate(UUID id, String username) {
        new ValidationErrors()
                .addIf(userRepository.existsByUsernameAndIdNot(username, id),
                        "username: Username already registered in the system")
                .throwIfAny();
    }

    /**
     * Indica se o usuário é o último ADMIN do sistema — é ADMIN e não há outro.
     * Base do invariante "≥1 admin" (sempre existe ao menos um administrador): delete() e update()
     * recusam a operação (ConflictException) quando ela zeraria os administradores.
     *
     * A contagem usa findByRoleWithLock (PESSIMISTIC_WRITE) para serializar remoções e
     * rebaixamentos concorrentes de admins — sem o lock, dois deletes simultâneos de admins
     * distintos poderiam ambos passar no check e zerar os administradores (TOCTOU).
     *
     * @param user usuário-alvo da operação
     * @return true se remover ou rebaixar este usuário deixaria o sistema sem ADMIN
     */
    private boolean isLastAdmin(User user) {
        return user.getRole() == UserRole.ADMIN
                && userRepository.findByRoleWithLock(UserRole.ADMIN).size() <= 1;
    }
}
