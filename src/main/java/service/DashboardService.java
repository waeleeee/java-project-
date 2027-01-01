package service;

import entity.MaintenanceHistory;
import entity.MaintenanceRequest;
import enums.EquipmentStatus;
import enums.RequestStatus;
import enums.RoleName;
import java.util.ArrayList;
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

    private static final List<RequestStatus> OPEN = List.of(RequestStatus.NEW, RequestStatus.PENDING,
            RequestStatus.APPROVED, RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS);

    private final OutcomeService outcomes = new OutcomeService();

    /** Something this user can act on now. */
    public static final class Todo {
        private final String text;
        private final String path;

        private Todo(String text, String path) {
            this.text = text;
            this.path = path;
        }

        public String getText() { return text; }
        public String getPath() { return path; }
    }

    public static class Dashboard {
        private List<Todo> todos;
        private Map<RequestStatus, Long> openRequests;
        public Map<String, Long> cards = new LinkedHashMap<>();
        public List<MaintenanceRequest> recentRequests;
        public Map<EquipmentStatus, Long> equipmentOverview;
        public List<MaintenanceHistory> recentActivity;

        public List<Todo> getTodos() { return todos; }
        public Map<RequestStatus, Long> getOpenRequests() { return openRequests; }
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
            d.openRequests = new EnumMap<>(RequestStatus.class);
            for (RequestStatus s : OPEN) {
                d.openRequests.put(s, by.getOrDefault(s, 0L));
            }
            d.todos = todos(userId, role, by);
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

    private List<Todo> todos(Long userId, RoleName role, Map<RequestStatus, Long> by) {
        List<Todo> todos = new ArrayList<>();
        for (MaintenanceRequest request : outcomes.awaitingConfirmation(userId)) {
            todos.add(new Todo("Is \"" + request.getTitle() + "\" still fixed?", "/requests/view?id=" + request.getId()));
        }
        if (AccessPolicy.isStaff(role)) {
            count(todos, by.get(RequestStatus.NEW), "new request", "to review", "/requests?status=NEW");
            count(todos, by.get(RequestStatus.APPROVED), "approved request", "to assign", "/requests?status=APPROVED");
        } else if (role == RoleName.TECHNICIAN) {
            count(todos, by.get(RequestStatus.ASSIGNED), "intervention", "to start", "/interventions?status=ASSIGNED");
        }
        if (role != RoleName.EMPLOYEE) {
            OutcomeService.Queue queue = outcomes.queue(userId, role);
            count(todos, (long) queue.getDisputes().size(), "returned problem", "to rule on", "/knowledge/validation");
            count(todos, (long) queue.getUnconfirmed().size(), "unconfirmed repair", "to check", "/knowledge/validation");
        }
        return todos;
    }

    private static void count(List<Todo> todos, Long count, String noun, String action, String path) {
        if (count != null && count > 0) {
            todos.add(new Todo(count + " " + noun + (count == 1 ? " " : "s ") + action, path));
        }
    }
}
