package controller;

import entity.Intervention;
import enums.RequestStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import repository.MaintenanceHistoryRepository;
import repository.UserRepository;
import service.DiagnosisService;
import service.InterventionService;
import service.PreventiveMaintenanceService;
import service.PlanningService;

/** Interventions: staff see all, technicians see and update only their own. */
@WebServlet(name = "InterventionServlet", urlPatterns = "/interventions/*")
public class InterventionServlet extends BaseServlet {
    private final InterventionService interventions = new InterventionService();
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final PreventiveMaintenanceService preventive = new PreventiveMaintenanceService();
    private final MaintenanceHistoryRepository history = new MaintenanceHistoryRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        switch (sub(req)) {
            case "":
                RequestStatus st = enumOrNull(req, "status", RequestStatus.class);
                setPaginatedItems(req, interventions.list(userId(req), role(req), st));
                req.setAttribute("statuses", RequestStatus.values());
                req.setAttribute("statusFilter", st);
                render(req, resp, "interventions/list", "Interventions", "interventions");
                break;
            case "/view":
                Intervention i = interventions.get(idParam(req, "id"), userId(req), role(req));
                req.setAttribute("i", i);
                if (i.getMaintenanceRequest().isPreventive()) {
                    req.setAttribute("preventiveChecklist",
                            preventive.checklistForIntervention(i.getId(), userId(req), role(req)));
                }
                req.setAttribute("repairCount", diagnosis.repairCount(i.getId()));
                req.setAttribute("canDiagnose", diagnosis.canView(i.getMaintenanceRequest(), userId(req), role(req)));
                req.setAttribute("canAct", role(req) == RoleName.TECHNICIAN
                        && (i.getStatus() == RequestStatus.ASSIGNED || i.getStatus() == RequestStatus.IN_PROGRESS));
                boolean canManageSchedule = (role(req) == RoleName.ADMIN || role(req) == RoleName.MANAGER)
                        && (i.getStatus() == RequestStatus.ASSIGNED || i.getStatus() == RequestStatus.IN_PROGRESS);
                req.setAttribute("canManageSchedule", canManageSchedule);
                req.setAttribute("scheduleHistory", util.Db.read(() -> history.findByIntervention(i.getId())));
                if (canManageSchedule) {
                    req.setAttribute("technicians", util.Db.read(() -> new UserRepository()
                            .findByRole(RoleName.TECHNICIAN).stream().filter(entity.User::isEnabled).toList()));
                    LocalDateTime defaultStart = i.getScheduledDate();
                    if (defaultStart == null || defaultStart.isBefore(LocalDateTime.now())) {
                        defaultStart = LocalDateTime.now().plusHours(1).withSecond(0).withNano(0);
                    }
                    req.setAttribute("scheduleStart", util.Dates.formatLocalInput(defaultStart));
                }
                render(req, resp, "interventions/view", "Intervention #" + i.getId(), "interventions");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/plan".equals(sub(req))) {
            require(req, RoleName.ADMIN, RoleName.MANAGER);
            Long id = idParam(req, "id");
            interventions.plan(id, idParam(req, "technicianId"), util.Dates.parseLocal(str(req, "scheduledDate")),
                    intParam(req, "durationMinutes", PlanningService.DEFAULT_DURATION_MINUTES),
                    str(req, "reason"), userId(req));
            flash(req, "success", "Intervention plan updated");
            redirect(req, resp, "/interventions/view?id=" + id);
            return;
        }
        if ("/checklist".equals(sub(req))) {
            require(req, RoleName.TECHNICIAN);
            String completed = str(req, "completed");
            if (!"true".equals(completed) && !"false".equals(completed)) {
                throw new IllegalArgumentException("Invalid checklist status");
            }
            Long id = idParam(req, "id");
            preventive.setChecklistItem(id, idParam(req, "itemId"), Boolean.parseBoolean(completed), userId(req));
            flash(req, "success", "Preventive checklist updated");
            redirect(req, resp, "/interventions/view?id=" + id);
            return;
        }
        require(req, RoleName.TECHNICIAN);
        if (!"/update".equals(sub(req))) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Long id = idParam(req, "id");
        int progress = 0;
        String p = str(req, "progress");
        if (p != null && !p.isEmpty()) {
            try {
                progress = Integer.parseInt(p);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Progress must be a number");
            }
        }
        interventions.update(id, userId(req), str(req, "action"), progress, str(req, "notes"), str(req, "workPerformed"));
        flash(req, "success", "Intervention updated");
        redirect(req, resp, "/interventions/view?id=" + id);
    }
}
