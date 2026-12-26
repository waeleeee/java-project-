package repository;

import jakarta.persistence.EntityManager;
import java.util.List;
import util.Db;

/** Generic persistence operations. Must be called inside Db.read / Db.tx. */
public abstract class AbstractRepository<T> {
    private final Class<T> type;

    protected AbstractRepository(Class<T> type) {
        this.type = type;
    }

    protected EntityManager em() {
        return Db.em();
    }

    public T findById(Long id) {
        return id == null ? null : em().find(type, id);
    }

    public List<T> findAll() {
        return em().createQuery("SELECT e FROM " + type.getSimpleName() + " e ORDER BY e.id", type).getResultList();
    }

    public T save(T entity) {
        em().persist(entity);
        return entity;
    }

    public void delete(T entity) {
        em().remove(entity);
    }

    public long count() {
        return em().createQuery("SELECT COUNT(e) FROM " + type.getSimpleName() + " e", Long.class).getSingleResult();
    }
}
