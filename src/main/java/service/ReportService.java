package service;

import entity.Intervention;
import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import entity.User;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import repository.InterventionRepository;
import repository.MaintenanceHistoryRepository;
import repository.MaintenanceRequestRepository;
import repository.UserRepository;
import util.Db;

public class ReportService {
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final InterventionRepository interventions = new InterventionRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();
    private final UserRepository users = new UserRepository();

    /** One row of the technician workload report. */
    public static class WorkloadRow {
        private final User technician;
        private final long open;
        private final long completed;

        public WorkloadRow(User technician, long open, long completed) {
            this.technician = technician;
            this.open = open;
            this.completed = completed;
        }

        public User getTechnician() { return technician; }
        public long getOpen() { return open; }
        public long getCompleted() { return completed; }
    }

    public Map<RequestStatus, Long> requestsByStatus() {
        return Db.read(() -> {
            Map<RequestStatus, Long> m = new EnumMap<>(RequestStatus.class);
            for (RequestStatus s : RequestStatus.values()) m.put(s, 0L);
            for (MaintenanceRequest r : requests.findAll()) m.merge(r.getStatus(), 1L, Long::sum);
            return m;
        });
    }

    public Map<Priority, Long> requestsByPriority() {
        return Db.read(() -> {
            Map<Priority, Long> m = new EnumMap<>(Priority.class);
            for (Priority p : Priority.values()) m.put(p, 0L);
            for (MaintenanceRequest r : requests.findAll()) m.merge(r.getPriority(), 1L, Long::sum);
            return m;
        });
    }

    public List<WorkloadRow> technicianWorkload() {
        return Db.read(() -> {
            List<Intervention> all = interventions.findAll();
            List<WorkloadRow> rows = new ArrayList<>();
            for (User t : users.findByRole(RoleName.TECHNICIAN)) {
                long open = all.stream().filter(i -> i.getTechnician().getId().equals(t.getId())
                        && (i.getStatus() == RequestStatus.ASSIGNED || i.getStatus() == RequestStatus.IN_PROGRESS)).count();
                long done = all.stream().filter(i -> i.getTechnician().getId().equals(t.getId())
                        && i.getStatus() == RequestStatus.COMPLETED).count();
                rows.add(new WorkloadRow(t, open, done));
            }
            return rows;
        });
    }

    public List<Intervention> completedInterventions() {
        return Db.read(() -> interventions.findFiltered(null, RequestStatus.COMPLETED));
    }

    public List<MaintenanceHistory> recentHistory(int max) {
        return Db.read(() -> history.findRecent(max));
    }
}
