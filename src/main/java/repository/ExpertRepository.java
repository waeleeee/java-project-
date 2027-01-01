package repository;

import entity.ExpertQualification;
import entity.ExpertReview;
import java.util.List;

/** Expert qualifications and the current opinions of those experts. */
public class ExpertRepository extends AbstractRepository<ExpertQualification> {
    public ExpertRepository() {
        super(ExpertQualification.class);
    }

    @Override
    public List<ExpertQualification> findAll() {
        return em().createQuery("SELECT q FROM ExpertQualification q "
                + "ORDER BY LOWER(q.equipmentType.name), q.user.lastName", ExpertQualification.class).getResultList();
    }

    public boolean isExpert(Long userId, Long equipmentTypeId) {
        return em().createQuery("SELECT COUNT(q) FROM ExpertQualification q "
                        + "WHERE q.user.id = :user AND q.equipmentType.id = :type", Long.class)
                .setParameter("user", userId).setParameter("type", equipmentTypeId).getSingleResult() > 0;
    }

    public List<Long> typesOf(Long userId) {
        return em().createQuery("SELECT q.equipmentType.id FROM ExpertQualification q WHERE q.user.id = :user", Long.class)
                .setParameter("user", userId).getResultList();
    }

    /** Current opinions, newest first; every solution when solutionId is null. */
    public List<ExpertReview> currentReviews(Long solutionId) {
        return em().createQuery("SELECT r FROM ExpertReview r WHERE r.supersededAt IS NULL "
                        + "AND (:solution IS NULL OR r.solution.id = :solution) ORDER BY r.createdAt DESC", ExpertReview.class)
                .setParameter("solution", solutionId).getResultList();
    }

    public void saveReview(ExpertReview review) {
        em().persist(review);
    }
}
