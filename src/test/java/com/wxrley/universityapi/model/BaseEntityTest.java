package com.wxrley.universityapi.model;

import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Cobre o contrato de equals/hashCode da BaseEntity:
 *  - identidade por id (com proteção a entidades transientes)
 *  - desigualdade entre subclasses distintas
 *  - desembrulho de HibernateProxy (proxies LAZY batem com a instância concreta)
 *  - hashCode estável antes e depois do flush (id null → UUID).
 */
class BaseEntityTest {

    private static class TestEntityA extends BaseEntity {
    }

    private static class TestEntityB extends BaseEntity {
    }

    /**
     * Subclasse de TestEntityA que também implementa HibernateProxy.
     * Simula um proxy LAZY do Hibernate sem precisar de bytecode-enhancement em runtime —
     * o BaseEntity.equals/hashCode só consulta getHibernateLazyInitializer().getPersistentClass().
     */
    private static class TestEntityAProxy extends TestEntityA implements HibernateProxy {
        private final LazyInitializer initializer;

        private TestEntityAProxy(LazyInitializer initializer) {
            this.initializer = initializer;
        }

        @Override
        public LazyInitializer getHibernateLazyInitializer() {
            return initializer;
        }

        @Override
        public Object writeReplace() {
            return null;
        }
    }

    private static TestEntityA entityA(UUID id) {
        TestEntityA e = new TestEntityA();
        if (id != null) {
            ReflectionTestUtils.setField(e, "id", id);
        }
        return e;
    }

    private static TestEntityAProxy proxyA(UUID id) {
        LazyInitializer initializer = mock(LazyInitializer.class);
        doReturn(TestEntityA.class).when(initializer).getPersistentClass();
        TestEntityAProxy proxy = new TestEntityAProxy(initializer);
        if (id != null) {
            ReflectionTestUtils.setField(proxy, "id", id);
        }
        return proxy;
    }

    @Test
    void equals_shouldReturnTrue_whenSameReference() {
        TestEntityA entity = entityA(UUID.randomUUID());

        assertEquals(entity, entity);
    }

    @Test
    void equals_shouldReturnFalse_whenOtherIsNull() {
        TestEntityA entity = entityA(UUID.randomUUID());

        assertNotEquals(null, entity);
    }

    @Test
    void equals_shouldReturnFalse_whenDifferentSubclass() {
        UUID id = UUID.randomUUID();
        TestEntityA a = entityA(id);
        TestEntityB b = new TestEntityB();
        ReflectionTestUtils.setField(b, "id", id);

        assertNotEquals(a, b);
    }

    @Test
    void equals_shouldReturnFalse_whenBothAreTransient() {
        assertNotEquals(entityA(null), entityA(null));
    }

    @Test
    void equals_shouldReturnFalse_whenOneSideIsTransient() {
        TestEntityA transientEntity = entityA(null);
        TestEntityA persistedEntity = entityA(UUID.randomUUID());

        assertNotEquals(transientEntity, persistedEntity);
        assertNotEquals(persistedEntity, transientEntity);
    }

    @Test
    void equals_shouldReturnTrue_whenIdsAreEqual() {
        UUID id = UUID.randomUUID();

        assertEquals(entityA(id), entityA(id));
    }

    @Test
    void equals_shouldReturnFalse_whenIdsAreDifferent() {
        assertNotEquals(entityA(UUID.randomUUID()), entityA(UUID.randomUUID()));
    }

    @Test
    void equals_shouldUnwrapHibernateProxy_whenComparingProxyToConcrete() {
        UUID id = UUID.randomUUID();
        TestEntityA concrete = entityA(id);
        TestEntityAProxy proxy = proxyA(id);

        assertEquals(concrete, proxy);
        assertEquals(proxy, concrete);
    }

    @Test
    void hashCode_shouldBeStable_acrossIdAssignment() {
        TestEntityA entity = new TestEntityA();
        int hashBeforeFlush = entity.hashCode();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        int hashAfterFlush = entity.hashCode();

        assertEquals(hashBeforeFlush, hashAfterFlush);
    }

    @Test
    void hashCode_shouldBeEqual_forInstancesOfSameSubclass() {
        assertEquals(
                entityA(UUID.randomUUID()).hashCode(),
                entityA(UUID.randomUUID()).hashCode()
        );
    }

    @Test
    void hashCode_shouldBeDifferent_forDistinctSubclasses() {
        TestEntityA a = entityA(UUID.randomUUID());
        TestEntityB b = new TestEntityB();
        ReflectionTestUtils.setField(b, "id", UUID.randomUUID());

        assertNotEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void hashCode_shouldUseEffectiveClass_forHibernateProxy() {
        TestEntityA concrete = new TestEntityA();
        TestEntityAProxy proxy = proxyA(UUID.randomUUID());

        assertEquals(concrete.hashCode(), proxy.hashCode());
    }
}
