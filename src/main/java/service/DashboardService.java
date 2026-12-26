package service;

import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import enums.EquipmentStatus;
import enums.RequestStatus;
import enums.RoleName;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import repository.EquipmentRepository;
import repository.MaintenanceHistoryRepository;
import repository.MaintenanceRequestRepository;
import security.AccessPolicy;
import util.Db;

/** Builds the role-specific dashboard model. */
public class DashboardService {
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();

    public static class Dashboard {
        public Map<String, Long> cards = new LinkedHashMap<>();
        public List<MaintenanceRequest> recentRequests;
        public Map<EquipmentStatus, Long> equipmentOverview;
        public List<MaintenanceHistory> recentActivity;

        public Map<String, Long> getCards() { return cards; }
        public List<MaintenanceRequest> getRecentRequests() { return recentRequests; }
        public Map<EquipmentStatus, Long> getEquipmentOverview() { return equipmentOverview; }
        public List<MaintenanceHistory> getRecentActivity() { return recentActivity; }
    }

    public Dashboard build(Long userId, RoleName role) {
        return Db.read(() -> {
            Long requester = role == RoleName.EMPLOYEE ? userId : null;
            Long technician = role == RoleName.TECHNICIAN ? userId : null;
            List<MaintenanceRequest> mine = requests.search(requester, technician, null, null, null);
            Map<RequestStatus, Long> by = mine.stream()
                    .collect(Collectors.groupingBy(MaintenanceRequest::getStatus, () -> new EnumMap<>(RequestStatus.class),
                            Collectors.counting()));
            Dashboard d = new Dashboard();
            d.cards.put("Total requests", (long) mine.size());
            d.cards.put("Pending review", by.getOrDefault(RequestStatus.NEW, 0L) + by.getOrDefault(RequestStatus.PENDING, 0L));
            d.cards.put("In progress", by.getOrDefault(RequestStatus.ASSIGNED, 0L) + by.getOrDefault(RequestStatus.IN_PROGRESS, 0L));
            d.cards.put("Completed", by.getOrDefault(RequestStatus.COMPLETED, 0L));
            d.cards.put("Overdue SLA", requests.countOverdue(LocalDateTime.now(),
                    role == RoleName.EMPLOYEE ? userId : null,
                    role == RoleName.TECHNICIAN ? userId : null));
            d.recentRequests = mine.stream().limit(6).collect(Collectors.toList());
            if (AccessPolicy.isStaff(role)) {
                d.equipmentOverview = new EnumMap<>(EquipmentStatus.class);
                for (EquipmentStatus s : EquipmentStatus.values()) {
                    d.equipmentOverview.put(s, equipment.countByStatus(s));
                }
                d.recentActivity = history.findRecent(8);
            }
            return d;
        });
    }
}
