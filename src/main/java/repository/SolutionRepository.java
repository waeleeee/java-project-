package repository;

import entity.Solution;
import enums.SolutionStatus;
import java.util.List;

public class SolutionRepository extends AbstractRepository<Solution> {
    public SolutionRepository() {
        super(Solution.class);
    }

    /** Any filter may be null; the text is searched in the title, the steps and the cause. */
    public List<Solution> search(String q, Long equipmentTypeId, SolutionStatus status) {
        StringBuilder jpql = new StringBuilder("SELECT s FROM Solution s WHERE 1=1");
        boolean text = q != null && !q.isBlank();
        if (text) {
            jpql.append(" AND (LOWER(s.title) LIKE :q OR LOWER(s.steps) LIKE :q OR LOWER(s.cause.name) LIKE :q)");
        }
        if (equipmentTypeId != null) {
            jpql.append(" AND s.equipmentType.id = :type");
        }
        if (status != null) {
            jpql.append(" AND s.status = :status");
        }
        var query = em().createQuery(jpql.append(" ORDER BY LOWER(s.title), s.id DESC").toString(), Solution.class);
        if (text) query.setParameter("q", "%" + q.trim().toLowerCase() + "%");
        if (equipmentTypeId != null) query.setParameter("type", equipmentTypeId);
        if (status != null) query.setParameter("status", status);
        return query.getResultList();
    }

    public boolean publishedTitleExists(Solution solution) {
        return em().createQuery("SELECT COUNT(s) FROM Solution s WHERE s.status = :published "
                        + "AND s.equipmentType = :type AND s.cause = :cause AND LOWER(s.title) = :title AND s.id <> :id "
                        + "AND (:replaced IS NULL OR s.id <> :replaced)", Long.class)
                .setParameter("published", SolutionStatus.PUBLISHED).setParameter("type", solution.getEquipmentType())
                .setParameter("cause", solution.getCause()).setParameter("title", solution.getTitle().toLowerCase())
                .setParameter("id", solution.getId())
                .setParameter("replaced", solution.getReplaces() == null ? null : solution.getReplaces().getId())
                .getSingleResult() > 0;
    }

    public boolean isUsed(Long solutionId) {
        return em().createQuery("SELECT COUNT(a) FROM RepairAttempt a WHERE a.solution.id = :id", Long.class)
                .setParameter("id", solutionId).getSingleResult() > 0;
    }
}
