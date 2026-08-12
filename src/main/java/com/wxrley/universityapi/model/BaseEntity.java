package com.wxrley.universityapi.model;

import jakarta.persistence.*;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Superclasse abstrata das entidades de identidade própria.
 * Centraliza id (UUID via GenerationType.UUID), timestamps de auditoria
 * (createdAt/updatedAt populados pelo AuditingEntityListener), a versão de
 * locking otimista e o contrato unificado de equals/hashCode (Vlad Mihalcea pattern).
 *
 * Estendida por University, Department, Staff (abstrata, especializada em Teacher e Employee), Student, StudentCard e User.
 * Fora dela ficam as link entities TeacherEmployee e StudentEmployee, cuja chave é o próprio par associado.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Versão para locking otimista (JPA {@code @Version}). O Hibernate a gerencia sozinho:
     * atribui 0 no primeiro insert e incrementa a cada update, restringindo o UPDATE a
     * {@code WHERE id = ? AND version = ?}. Dois updates concorrentes na mesma linha: o segundo
     * encontra a versão já incrementada, afeta 0 linhas e falha com
     * {@code ObjectOptimisticLockingFailureException} (→ 409 no GlobalExceptionHandler), em vez de
     * sobrescrever em silêncio a alteração do primeiro (lost update). Fora do {@code equals}/
     * {@code hashCode} de propósito — identidade é por id, não por versão.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    /**
     * Compara entidades por id, tratando proxies LAZY do Hibernate.
     * Resolve a classe efetiva via HibernateProxy antes de getClass() == para
     * que proxies ByteBuddy batam com a instância concreta.
     * Entidades transientes (id == null) só são iguais à própria referência.
     *
     * O projeto não mantém coleções de entidade — as relações são mapeadas só pelo lado dono —,
     * então o contrato fica de pé para que a identidade continue correta se alguma passar a existir.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        Class<?> oEffectiveClass = o instanceof HibernateProxy hp
                ? hp.getHibernateLazyInitializer().getPersistentClass()
                : o.getClass();
        Class<?> thisEffectiveClass = this instanceof HibernateProxy hp
                ? hp.getHibernateLazyInitializer().getPersistentClass()
                : this.getClass();
        if (thisEffectiveClass != oEffectiveClass) return false;
        BaseEntity that = (BaseEntity) o;
        return id != null && Objects.equals(id, that.id);
    }

    /**
     * Hash constante por classe, retorna getClass().hashCode().
     * Não usa id porque ele muda de null para UUID no flush, e mudar o hashCode
     * de uma instância dentro de HashSet faz a entidade sumir do bucket.
     *
     * Tradeoff: instâncias da mesma subclasse caem no mesmo bucket, degrada
     * HashSet para O(n) — sem efeito prático enquanto o projeto não mantiver
     * coleções de entidade.
     */
    @Override
    public int hashCode() {
        return this instanceof HibernateProxy hp
                ? hp.getHibernateLazyInitializer().getPersistentClass().hashCode()
                : getClass().hashCode();
    }
}
