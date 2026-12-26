package repository;

import entity.TechnicianUnavailability;
import java.time.LocalDateTime;
import java.util.List;

public class TechnicianUnavailabilityRepository extends AbstractRepository<TechnicianUnavailability> {
    public TechnicianUnavailabilityRepository() {
        super(TechnicianUnavailability.class);
    }

    public List<TechnicianUnavailability> findOverlapping(Long technicianId, LocalDateTime from,
                                                           LocalDateTime until) {
        return em().createQuery("SELECT u FROM TechnicianUnavailability u WHERE u.technician.id = :technicianId "
                        + "AND u.startsAt < :until AND u.endsAt > :from ORDER BY u.startsAt",
                        TechnicianUnavailability.class)
                .setParameter("technicianId", technicianId)
                .setParameter("from", from)
                .setParameter("until", until)
                .getResultList();
    }

    public List<TechnicianUnavailability> findUpcoming(LocalDateTime now, int limit) {
        return em().createQuery("SELECT u FROM TechnicianUnavailability u WHERE u.endsAt >= :now "
                        + "ORDER BY u.startsAt, u.technician.lastName", TechnicianUnavailability.class)
                .setParameter("now", now)
                .setMaxResults(limit)
                .getResultList();
    }
}
