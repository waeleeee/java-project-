package controller;

import entity.Intervention;
import enums.ImmediateResult;
import enums.PhotoStage;
import enums.RequestStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import repository.MaintenanceHistoryRepository;
import repository.UserRepository;
import service.CatalogueService;
import service.DiagnosisService;
import service.InterventionService;
import service.PreventiveMaintenanceService;
import service.PlanningService;
import service.RepairAssistant;
import service.RepairPhotoService;
import service.RepairReport;
import util.PhotoFile;

/** Interventions: staff see all, technicians see and update only their own. */
@MultipartConfig(maxFileSize = 30L * 1024 * 1024, maxRequestSize = 125L * 1024 * 1024, fileSizeThreshold = 2 * 1024 * 1024)
@WebServlet(name = "InterventionServlet", urlPatterns = "/interventions/*")
public class InterventionServlet extends BaseServlet {
    private final InterventionService interventions = new InterventionService();
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final PreventiveMaintenanceService preventive = new PreventiveMaintenanceService();
    private final RepairAssistant assistant = new RepairAssistant();
    private final RepairPhotoService photos = new RepairPhotoService();
    private final CatalogueService catalogue = new CatalogueService();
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
                req.setAttribute("photos", photos.of(i.getId()));
                req.setAttribute("photoStages", PhotoStage.values());
                boolean canDiagnose = diagnosis.canView(i.getMaintenanceRequest(), userId(req), role(req));
                req.setAttribute("canDiagnose", canDiagnose);
                if (canDiagnose && !i.getMaintenanceRequest().isPreventive()) {
                    String seen = seen(req);
                    req.setAttribute("seen", seen);
                    req.setAttribute("advice", assistant.advise(i.getMaintenanceRequest(), seen, userId(req), role(req)));
                    req.setAttribute("causes", catalogue.causes());
                    req.setAttribute("results", ImmediateResult.values());
                }
                req.setAttribute("earlierWork", interventions.earlierWork(i, 3));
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
            case "/photo":
                byte[] photo = photos.image(idParam(req, "id"), "small".equals(str(req, "size")));
                resp.setContentType("image/jpeg");
                resp.setContentLength(photo.length);
                resp.setHeader("Cache-Control", "private, max-age=86400"); // a photo is never modified
                resp.getOutputStream().write(photo);
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    /** What the technician told the assistant; kept in the address so that it survives the next answer. */
    private String seen(HttpServletRequest req) {
        String seen = str(req, "seen");
        return seen == null || seen.isBlank() ? null : seen.substring(0, Math.min(300, seen.length()));
    }

    /** Actions of the technician on the work page. Returns false when the address is unknown. */
    private boolean work(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Long id;
        String anchor;
        switch (sub(req)) {
            case "/symptom":
                id = idParam(req, "id");
                diagnosis.saveObservation(interventions.get(id, userId(req), role(req)).getMaintenanceRequest().getId(),
                        idParam(req, "symptomId"), "true".equals(str(req, "present")), userId(req));
                flash(req, "success", "Noted. The advice has been updated.");
                anchor = "#assistant";
                break;
            case "/finish":
                id = idParam(req, "id");
                interventions.finish(id, new RepairReport(optionalId(req, "solutionId"), str(req, "cause"),
                        str(req, "newTitle"), str(req, "newSteps"), enumOrNull(req, "result", ImmediateResult.class),
                        str(req, "checkPerformed")), userId(req));
                flash(req, "success", "Work finished. Your explanation will help the next technician.");
                anchor = "";
                break;
            case "/photos":
                id = idParam(req, "id");
                List<PhotoFile> files = new ArrayList<>();
                for (Part part : req.getParts()) {
                    if ("photo".equals(part.getName()) && part.getSize() > 0) {
                        if (files.size() == RepairPhotoService.MAX_PER_INTERVENTION) {
                            throw new IllegalArgumentException("Send at most " + files.size() + " photos at a time");
                        }
                        try (var in = part.getInputStream()) {
                            files.add(PhotoFile.of(in.readNBytes(PhotoFile.MAX_BYTES + 1)));
                        }
                    }
                }
                photos.add(id, enumOrNull(req, "stage", PhotoStage.class), str(req, "caption"), files, userId(req));
                flash(req, "success", files.size() == 1 ? "Photo added" : files.size() + " photos added");
                anchor = "#photos";
                break;
            case "/photos/delete":
                id = photos.remove(idParam(req, "photoId"), userId(req));
                flash(req, "success", "Photo removed");
                anchor = "#photos";
                break;
            default:
                return false;
        }
        String seen = seen(req);
        redirect(req, resp, "/interventions/view?id=" + id
                + (seen == null ? "" : "&seen=" + URLEncoder.encode(seen, StandardCharsets.UTF_8)) + anchor);
        return true;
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
        if (work(req, resp)) {
            return;
        }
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
