package service;

import entity.MaintenanceRequest;
import java.time.LocalDateTime;
import java.util.List;
import repository.MaintenanceRequestRepository;
import repository.UserRepository;
import util.Db;

public class SlaAlertService {
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final NotificationService notifications = new NotificationService();
    private final UserRepository users = new UserRepository();

    public int notifyOverdueRequests() {
        return Db.tx(() -> {
            LocalDateTime now = LocalDateTime.now();
            List<MaintenanceRequest> overdue = requests.findOverdueUnalerted(now, 100);
            for (MaintenanceRequest request : overdue) {
                String message = "Request \"" + request.getTitle() + "\" (" + request.getPriority()
                        + ") passed its SLA due time " + request.getSlaDueAtText() + ".";
                notifications.notifyUser(request.getRequester(), "Maintenance request overdue", message,
                        "/requests/view?id=" + request.getId());
                if (request.getAssignedTechnicianId() != null) {
                    notifications.notifyUser(users.findById(request.getAssignedTechnicianId()),
                            "Assigned request overdue", message, "/requests/view?id=" + request.getId());
                }
                notifications.notifyManagers("SLA overdue: " + request.getTitle(), message,
                        "/requests/view?id=" + request.getId());
                request.setSlaAlertedAt(now);
            }
            return overdue.size();
        });
    }
}
