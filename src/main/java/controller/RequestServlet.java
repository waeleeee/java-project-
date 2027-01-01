package controller;

import entity.MaintenanceRequest;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import security.AccessPolicy;
import service.ApplicationSettingsService;
import service.CatalogueService;
import service.DiagnosisService;
import service.EquipmentService;
import service.InterventionService;
import service.MaintenanceRequestService;
import service.OutcomeService;
import service.PlanningService;
import service.ReportService;
import util.Dates;

/** Maintenance requests: create (everyone), review/assign (ADMIN, MANAGER), cancel (owner or staff). */
@WebServlet(name = "RequestServlet", urlPatterns = "/requests/*")
public class RequestServlet extends BaseServlet {
    private final MaintenanceRequestService requests = new MaintenanceRequestService();
    private final EquipmentService equipment = new EquipmentService();
    private final InterventionService interventions = new InterventionService();
    private final ReportService reports = new ReportService();
    private final ApplicationSettingsService applicationSettings = new ApplicationSettingsService();
    private final CatalogueService catalogue = new CatalogueService();
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final OutcomeService outcomes = new OutcomeService();

    private static List<Long> symptomIds(HttpServletRequest req) {
        String[] selected = req.getParameterValues("symptomId");
        try {
            return selected == null ? List.of() : Arrays.stream(selected).map(Long::valueOf).toList();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Select symptoms from the list");
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("priorities", Priority.values());
        switch (sub(req)) {
            case "":
                String q = str(req, "q");
                RequestStatus st = enumOrNull(req, "status", RequestStatus.class);
                Priority pr = enumOrNull(req, "priority", Priority.class);
                setPaginatedItems(req, requests.list(userId(req), role(req), st, pr, q));
                req.setAttribute("statuses", RequestStatus.values());
                req.setAttribute("q", q);
                req.setAttribute("statusFilter", st);
                req.setAttribute("priorityFilter", pr);
                render(req, resp, "requests/list", "Maintenance requests", "requests");
                break;
            case "/create":
                req.setAttribute("equipmentList", equipment.search(null, null));
                req.setAttribute("selectedEquipment", req.getParameter("equipmentId"));
                req.setAttribute("selectedPriority", applicationSettings.defaultPriority());
                req.setAttribute("symptoms", catalogue.symptoms());
                render(req, resp, "requests/form", "New request", "requests");
                break;
            case "/view":
                MaintenanceRequest r = requests.get(idParam(req, "id"), userId(req), role(req));
                RoleName role = role(req);
                boolean staff = AccessPolicy.isStaff(role);
                boolean owner = r.getRequester().getId().equals(userId(req));
                req.setAttribute("r", r);
                req.setAttribute("interventions", requests.interventionsOf(r.getId()));
                req.setAttribute("canReview", staff && (r.getStatus() == RequestStatus.NEW || r.getStatus() == RequestStatus.PENDING));
                req.setAttribute("canAssign", staff && r.getStatus() == RequestStatus.APPROVED);
                req.setAttribute("canCancel", (staff && !util.RequestWorkflow.isFinal(r.getStatus())
                        && r.getStatus() != RequestStatus.IN_PROGRESS)
                        || (owner && (r.getStatus() == RequestStatus.NEW || r.getStatus() == RequestStatus.PENDING)));
                if (staff && r.getStatus() == RequestStatus.APPROVED) {
                    req.setAttribute("workload", reports.technicianWorkload());
                    req.setAttribute("estimatedDurationDefault", r.isPreventive()
                            ? r.getPreventiveDurationMinutes() : PlanningService.DEFAULT_DURATION_MINUTES);
                    req.setAttribute("scheduledDateDefault",
                            Dates.formatLocalInput(java.time.LocalDateTime.now().plusHours(1)));
                }
                req.setAttribute("canDiagnose", diagnosis.canView(r, userId(req), role));
                if (r.getStatus() == RequestStatus.COMPLETED) {
                    req.setAttribute("followUp", outcomes.followUp(r, userId(req), role));
                    req.setAttribute("today", java.time.LocalDate.now());
                }
                req.setAttribute("returnedFrom", outcomes.reportedAs(r.getId()));
                req.setAttribute("suggestedTechnicianId", str(req, "technicianId"));
                req.setAttribute("suggestedScheduledDate", str(req, "scheduledDate"));
                req.setAttribute("suggestedDuration", str(req, "durationMinutes"));
                render(req, resp, "requests/view", "Request #" + r.getId(), "requests");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Long me = userId(req);
        switch (sub(req)) {
            case "/create":
                Priority priority = enumOrNull(req, "priority", Priority.class);
                if (priority == null) {
                    priority = applicationSettings.defaultPriority();
                }
                MaintenanceRequest created = requests.create(me, idParam(req, "equipmentId"), str(req, "title"),
                        str(req, "description"), priority, symptomIds(req));
                flash(req, "success", "Request submitted");
                redirect(req, resp, "/requests/view?id=" + created.getId());
                break;
            case "/review":
                require(req, RoleName.ADMIN, RoleName.MANAGER);
                Long id = idParam(req, "id");
                requests.review(id, str(req, "decision"), enumOrNull(req, "priority", Priority.class),
                        str(req, "reason"), me);
                flash(req, "success", "Request updated");
                redirect(req, resp, "/requests/view?id=" + id);
                break;
            case "/assign":
                require(req, RoleName.ADMIN, RoleName.MANAGER);
                Long rid = idParam(req, "id");
                interventions.assign(rid, idParam(req, "technicianId"), Dates.parseLocal(str(req, "scheduledDate")),
                        intParam(req, "durationMinutes", PlanningService.DEFAULT_DURATION_MINUTES), me);
                flash(req, "success", "Technician assigned and intervention scheduled");
                redirect(req, resp, "/requests/view?id=" + rid);
                break;
            case "/confirm":
                Long confirmed = idParam(req, "id");
                outcomes.confirmFixed(confirmed, str(req, "details"), me);
                flash(req, "success", "Thank you. Your confirmation was added to the evidence for this repair.");
                redirect(req, resp, "/requests/view?id=" + confirmed);
                break;
            case "/returned":
                MaintenanceRequest returned = outcomes.reportReturn(idParam(req, "id"), dateParam(req, "occurredOn"),
                        str(req, "details"), me, role(req));
                flash(req, "success", "New request #" + returned.getId() + " was created and linked to the earlier repair");
                redirect(req, resp, "/requests/view?id=" + returned.getId());
                break;
            case "/cancel":
                Long cid = idParam(req, "id");
                requests.cancel(cid, me, role(req));
                flash(req, "success", "Request cancelled");
                redirect(req, resp, "/requests/view?id=" + cid);
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
