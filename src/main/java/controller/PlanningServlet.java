package controller;

import enums.Priority;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import service.EquipmentService;
import service.PlanningService;
import service.UserService;

@WebServlet(name = "PlanningServlet", urlPatterns = "/planning/*")
public class PlanningServlet extends BaseServlet {
    private final PlanningService planning = new PlanningService();
    private final UserService users = new UserService();
    private final EquipmentService equipment = new EquipmentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        switch (sub(req)) {
            case "":
                require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
                showCalendar(req, resp);
                break;
            case "/workload":
                require(req, RoleName.ADMIN, RoleName.MANAGER);
                showWorkload(req, resp);
                break;
            case "/availability":
                require(req, RoleName.ADMIN, RoleName.MANAGER);
                req.setAttribute("technicians", enabledTechnicians());
                req.setAttribute("unavailability", planning.upcomingUnavailability());
                render(req, resp, "planning/availability", "Technician availability", "planning");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void showCalendar(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String view = "week".equals(str(req, "view")) ? "week" : "month";
        LocalDate anchor = dateParam(req, "date");
        if (anchor == null) {
            anchor = LocalDate.now();
        }
        Long technicianId = optionalId(req, "technicianId");
        Long equipmentId = optionalId(req, "equipmentId");
        Priority priority = enumOrNull(req, "priority", Priority.class);
        PlanningService.CalendarView calendar = planning.calendar(userId(req), role(req), view, anchor,
                technicianId, equipmentId, priority);
        req.setAttribute("calendar", calendar);
        req.setAttribute("view", view);
        req.setAttribute("selectedTechnicianId", technicianId);
        req.setAttribute("selectedEquipmentId", equipmentId);
        req.setAttribute("selectedPriority", priority);
        req.setAttribute("priorities", Priority.values());
        req.setAttribute("equipmentList", equipment.search(null, null));
        if (role(req) != RoleName.TECHNICIAN) {
            req.setAttribute("technicians", enabledTechnicians());
        }
        render(req, resp, "planning/calendar", "Intervention planning", "planning");
    }

    private void showWorkload(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        LocalDate anchor = dateParam(req, "weekOf");
        if (anchor == null) {
            anchor = LocalDate.now();
        }
        LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        req.setAttribute("weekOf", weekStart);
        req.setAttribute("weekEnd", weekStart.plusDays(6));
        req.setAttribute("workload", planning.workload(weekStart, weekStart.plusDays(6)));
        req.setAttribute("approvedRequests", planning.approvedRequests());

        Long requestId = optionalId(req, "requestId");
        LocalDateTime scheduledDate = util.Dates.parseLocal(str(req, "scheduledDate"));
        int duration = intParam(req, "durationMinutes", PlanningService.DEFAULT_DURATION_MINUTES);
        if (requestId != null && scheduledDate != null) {
            req.setAttribute("selectedRequestId", requestId);
            req.setAttribute("selectedScheduledDate", str(req, "scheduledDate"));
            req.setAttribute("selectedDuration", duration);
            req.setAttribute("suggestions", planning.suggestions(requestId, scheduledDate, duration));
        }
        render(req, resp, "planning/workload", "Technician workload", "planning");
    }

    private List<entity.User> enabledTechnicians() {
        return users.search(null, RoleName.TECHNICIAN).stream().filter(entity.User::isEnabled).toList();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        if (!"/availability".equals(sub(req))) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        planning.addUnavailability(idParam(req, "technicianId"), util.Dates.parseLocal(str(req, "startDate")),
                util.Dates.parseLocal(str(req, "endDate")), str(req, "reason"), userId(req));
        flash(req, "success", "Technician unavailability saved");
        redirect(req, resp, "/planning/availability");
    }

    private Long optionalId(HttpServletRequest req, String name) {
        String value = str(req, name);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + name);
        }
    }
}
