package repository;

import entity.User;
import enums.RoleName;
import jakarta.persistence.LockModeType;
import java.util.List;

public class UserRepository extends AbstractRepository<User> {
    public UserRepository() {
        super(User.class);
    }

    public User findByUsername(String username) {
        List<User> r = em().createQuery("SELECT u FROM User u WHERE LOWER(u.username) = :n", User.class)
                .setParameter("n", username.toLowerCase()).getResultList();
        return r.isEmpty() ? null : r.get(0);
    }

    public User findByEmail(String email) {
        List<User> r = em().createQuery("SELECT u FROM User u WHERE LOWER(u.email) = :e", User.class)
                .setParameter("e", email.toLowerCase()).getResultList();
        return r.isEmpty() ? null : r.get(0);
    }

    public List<User> search(String q, RoleName role) {
        StringBuilder jpql = new StringBuilder("SELECT u FROM User u WHERE 1=1");
        if (q != null && !q.isBlank()) {
            jpql.append(" AND (LOWER(u.username) LIKE :q OR LOWER(u.email) LIKE :q"
                    + " OR LOWER(u.firstName) LIKE :q OR LOWER(u.lastName) LIKE :q)");
        }
        if (role != null) {
            jpql.append(" AND u.role = :role");
        }
        jpql.append(" ORDER BY u.lastName, u.firstName");
        var query = em().createQuery(jpql.toString(), User.class);
        if (q != null && !q.isBlank()) {
            query.setParameter("q", "%" + q.trim().toLowerCase() + "%");
        }
        if (role != null) {
            query.setParameter("role", role);
        }
        return query.getResultList();
    }

    public List<User> findByRole(RoleName role) {
        return search(null, role);
    }

    public List<User> findEnabledByRoles(RoleName... roles) {
        return em().createQuery("SELECT u FROM User u WHERE u.enabled = true AND u.role IN :roles", User.class)
                .setParameter("roles", List.of(roles)).getResultList();
    }

    public User lockForScheduling(Long id) {
        List<User> result = em().createQuery("SELECT u FROM User u WHERE u.id = :id", User.class)
                .setParameter("id", id)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        return result.isEmpty() ? null : result.get(0);
    }
}
