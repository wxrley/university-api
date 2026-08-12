package com.wxrley.universityapi.repository;

import com.wxrley.universityapi.enums.UserRole;
import com.wxrley.universityapi.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositório Spring Data JPA de {@link User}.
 *
 * Além do CRUD herdado, expõe a busca por username (usada na autenticação via {@code UserDetailsService}),
 * as checagens de unicidade do username e a contagem de admins sob lock para a invariante "≥1 admin".
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByUsernameAndIdNot(String username, UUID id);

    /**
     * Retorna os usuários de um dado role sob lock pessimista de escrita.
     *
     * O {@link LockModeType#PESSIMISTIC_WRITE} serializa remoções/rebaixamentos
     * concorrentes de ADMIN para preservar a invariante "≥1 admin" — sem o lock, dois
     * deletes simultâneos poderiam ambos ler a contagem antiga e zerar os admins.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role")
    List<User> findByRoleWithLock(@Param("role") UserRole role);
}
