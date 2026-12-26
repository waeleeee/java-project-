package util;

import config.HibernateConfig;
import jakarta.persistence.EntityManager;
import java.util.function.Supplier;

/**
 * Unit-of-work helper. Services wrap their logic in {@link #read} or {@link #tx};
 * repositories obtain the active EntityManager with {@link #em()}.
 * Nested calls join the outer unit of work.
 */
public final class Db {
    private static final ThreadLocal<EntityManager> CURRENT = new ThreadLocal<>();

    private Db() {
    }

    public static EntityManager em() {
        EntityManager em = CURRENT.get();
        if (em == null) {
            throw new IllegalStateException("No active unit of work: call repositories from Db.read/Db.tx");
        }
        return em;
    }

    public static <T> T read(Supplier<T> work) {
        if (CURRENT.get() != null) {
            return work.get();
        }
        EntityManager em = HibernateConfig.createEntityManager();
        CURRENT.set(em);
        try {
            return work.get();
        } finally {
            CURRENT.remove();
            em.close();
        }
    }

    public static <T> T tx(Supplier<T> work) {
        if (CURRENT.get() != null) {
            return work.get();
        }
        EntityManager em = HibernateConfig.createEntityManager();
        CURRENT.set(em);
        try {
            em.getTransaction().begin();
            T result = work.get();
            em.getTransaction().commit();
            return result;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            ConflictException conflict = PersistenceConflict.asConflict(e);
            if (conflict != null) {
                throw conflict;
            }
            throw e;
        } finally {
            CURRENT.remove();
            em.close();
        }
    }

    public static void tx(Runnable work) {
        tx(() -> {
            work.run();
            return null;
        });
    }
}
