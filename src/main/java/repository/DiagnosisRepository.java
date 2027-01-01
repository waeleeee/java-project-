package repository;

import entity.CauseHypothesis;
import entity.SymptomObservation;
import enums.HypothesisStatus;
import enums.RecurrenceAssessment;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import knowledge.PastCase;

/** Symptoms and causes recorded on requests, and the past cases the diagnosis learns from. */
public class DiagnosisRepository extends AbstractRepository<CauseHypothesis> {
    public DiagnosisRepository() {
        super(CauseHypothesis.class);
    }

    public List<SymptomObservation> observations(Long requestId) {
        return em().createQuery("SELECT o FROM SymptomObservation o WHERE o.maintenanceRequest.id = :id "
                        + "ORDER BY o.symptom.phenomenon, o.symptom.name", SymptomObservation.class)
                .setParameter("id", requestId).getResultList();
    }

    public void save(SymptomObservation observation) {
        em().persist(observation);
    }

    public void delete(SymptomObservation observation) {
        em().remove(observation);
    }

    public List<CauseHypothesis> hypotheses(Long requestId) {
        return em().createQuery("SELECT h FROM CauseHypothesis h WHERE h.maintenanceRequest.id = :id ORDER BY h.id",
                CauseHypothesis.class).setParameter("id", requestId).getResultList();
    }

    /**
     * Requests on this type of equipment with at least one confirmed cause. A request ruled to be the same fault coming
     * back is left out, otherwise one fault would be learned twice.
     */
    public List<PastCase> solvedCases(Long equipmentTypeId, Long excludedRequestId) {
        Map<Long, Set<Long>> causes = new LinkedHashMap<>();
        List<Object[]> confirmed = em().createQuery("SELECT h.maintenanceRequest.id, h.cause.id FROM CauseHypothesis h "
                        + "WHERE h.status = :confirmed AND h.maintenanceRequest.equipment.equipmentType.id = :type "
                        + "AND h.maintenanceRequest.id <> :excluded AND NOT EXISTS (SELECT r.id FROM Recurrence r "
                        + "WHERE r.newRequest = h.maintenanceRequest AND r.assessment = :same) "
                        + "ORDER BY h.maintenanceRequest.id", Object[].class)
                .setParameter("confirmed", HypothesisStatus.CONFIRMED).setParameter("type", equipmentTypeId)
                .setParameter("excluded", excludedRequestId).setParameter("same", RecurrenceAssessment.SAME_FAULT)
                .getResultList();
        for (Object[] row : confirmed) {
            causes.computeIfAbsent((Long) row[0], ignored -> new HashSet<>()).add((Long) row[1]);
        }
        if (causes.isEmpty()) {
            return List.of();
        }
        Map<Long, Map<Long, Boolean>> observed = new HashMap<>();
        List<Object[]> observations = em().createQuery("SELECT o.maintenanceRequest.id, o.symptom.id, o.present "
                        + "FROM SymptomObservation o WHERE o.maintenanceRequest.id IN :ids", Object[].class)
                .setParameter("ids", causes.keySet()).getResultList();
        for (Object[] row : observations) {
            observed.computeIfAbsent((Long) row[0], ignored -> new HashMap<>()).put((Long) row[1], (Boolean) row[2]);
        }
        return causes.entrySet().stream()
                .map(e -> new PastCase(e.getKey(), observed.getOrDefault(e.getKey(), Map.of()), e.getValue())).toList();
    }
}
