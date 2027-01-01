package repository;

import java.util.List;

/** Shared lists that are identified and sorted by a unique name: equipment types, symptoms and causes. */
public class CatalogueRepository<T> extends AbstractRepository<T> {
    private final Class<T> type;

    public CatalogueRepository(Class<T> type) {
        super(type);
        this.type = type;
    }

    @Override
    public List<T> findAll() {
        return em().createQuery("SELECT e FROM " + type.getSimpleName() + " e ORDER BY LOWER(e.name)", type)
                .getResultList();
    }

    public T findByName(String name) {
        return em().createQuery("SELECT e FROM " + type.getSimpleName() + " e WHERE LOWER(e.name) = :name", type)
                .setParameter("name", name.toLowerCase()).getResultStream().findFirst().orElse(null);
    }
}
