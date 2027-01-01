package repository;

import entity.OutcomeDecision;
import entity.OutcomeFeedback;
import entity.Recurrence;
import entity.RepairAttempt;
import enums.ImmediateResult;
import enums.RecurrenceAssessment;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Repair attempts and the feedback, decisions and recurrences attached to them. */
public class RepairAttemptRepository extends AbstractRepository<RepairAttempt> {
    private static final List<ImmediateResult> UNCONFIRMED = List.of(ImmediateResult.FULL, ImmediateResult.UNSURE);
    private static final String UNDECIDED = "NOT EXISTS (SELECT d.id FROM OutcomeDecision d WHERE d.repairAttempt = a "
            + "AND d.supersededAt IS NULL)";

    public RepairAttemptRepository() {
        super(RepairAttempt.class);
    }

    public List<RepairAttempt> findByRequest(Long requestId) {
        return em().createQuery("SELECT a FROM RepairAttempt a WHERE a.intervention.maintenanceRequest.id = :id "
                + "ORDER BY a.id", RepairAttempt.class).setParameter("id", requestId).getResultList();
    }

    public List<RepairAttempt> findByIntervention(Long interventionId) {
        return em().createQuery("SELECT a FROM RepairAttempt a WHERE a.intervention.id = :id ORDER BY a.id",
                RepairAttempt.class).setParameter("id", interventionId).getResultList();
    }

    public List<RepairAttempt> findBySolution(Long solutionId) {
        return em().createQuery("SELECT a FROM RepairAttempt a WHERE a.solution.id = :id ORDER BY a.id DESC",
                RepairAttempt.class).setParameter("id", solutionId).getResultList();
    }

    /** Serializes every decision about one attempt. */
    public RepairAttempt lock(Long id) {
        return em().find(RepairAttempt.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    /** Attempts reported as solved whose observation period is over and that nobody has confirmed yet. */
    public List<RepairAttempt> findUnconfirmed(LocalDate today) {
        return em().createQuery("SELECT a FROM RepairAttempt a WHERE a.observationEndsOn <= :today "
                        + "AND a.immediateResult IN :results AND " + UNDECIDED + " ORDER BY a.observationEndsOn, a.id",
                        RepairAttempt.class)
                .setParameter("today", today).setParameter("results", UNCONFIRMED).getResultList();
    }

    public OutcomeDecision currentDecision(Long attemptId) {
        return em().createQuery("SELECT d FROM OutcomeDecision d WHERE d.repairAttempt.id = :id "
                        + "AND d.supersededAt IS NULL", OutcomeDecision.class)
                .setParameter("id", attemptId).getResultStream().findFirst().orElse(null);
    }

    /** The only rows that are ever counted as evidence; every solution when solutionId is null. */
    public List<OutcomeDecision> currentDecisions(Long solutionId) {
        return em().createQuery("SELECT d FROM OutcomeDecision d WHERE d.supersededAt IS NULL "
                        + "AND (:solution IS NULL OR d.repairAttempt.solution.id = :solution) ORDER BY d.decidedAt DESC",
                        OutcomeDecision.class).setParameter("solution", solutionId).getResultList();
    }

    /** Replaces the current decision, if any. The old row is flushed first so the unique index stays satisfied. */
    public void decide(OutcomeDecision decision) {
        OutcomeDecision previous = currentDecision(decision.getRepairAttempt().getId());
        if (previous != null) {
            previous.setSupersededAt(LocalDateTime.now());
        }
        em().flush();
        em().persist(decision);
        em().flush();
    }

    public void save(OutcomeFeedback feedback) {
        em().persist(feedback);
    }

    public void save(Recurrence recurrence) {
        em().persist(recurrence);
    }

    public Recurrence lockRecurrence(Long id) {
        return em().find(Recurrence.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public List<Recurrence> pendingRecurrences() {
        return em().createQuery("SELECT r FROM Recurrence r WHERE r.assessment = :pending ORDER BY r.createdAt, r.id",
                Recurrence.class).setParameter("pending", RecurrenceAssessment.PENDING).getResultList();
    }

    public List<Recurrence> allRecurrences() {
        return em().createQuery("SELECT r FROM Recurrence r ORDER BY r.occurredOn DESC, r.id DESC", Recurrence.class)
                .getResultList();
    }

    public List<Recurrence> recurrencesOfRequest(Long requestId) {
        return em().createQuery("SELECT r FROM Recurrence r "
                        + "WHERE r.repairAttempt.intervention.maintenanceRequest.id = :id ORDER BY r.id", Recurrence.class)
                .setParameter("id", requestId).getResultList();
    }

    public List<Recurrence> recurrencesReportedAs(Long newRequestId) {
        return em().createQuery("SELECT r FROM Recurrence r WHERE r.newRequest.id = :id ORDER BY r.id", Recurrence.class)
                .setParameter("id", newRequestId).getResultList();
    }
}
