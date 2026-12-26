package controller;

import entity.PreventiveMaintenancePlan;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import service.EquipmentService;
import service.PreventiveMaintenanceService;

@WebServlet(name = "PreventiveMaintenanceServlet", urlPatterns = "/preventive-plans/*")
public class PreventiveMaintenanceServlet extends BaseServlet {
    private final PreventiveMaintenanceService preventive = new PreventiveMaintenanceService();
    private final EquipmentService equipment = new EquipmentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        switch (sub(req)) {
            case "":
                req.setAttribute("plans", preventive.listPlans());
                render(req, resp, "preventive-plans/list", "Preventive maintenance", "preventive");
                break;
            case "/create":
                showForm(req, resp, null);
                break;
            case "/edit":
                showForm(req, resp, preventive.getPlan(idParam(req, "id")));
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp, PreventiveMaintenanceService.PlanData data)
            throws ServletException, IOException {
        req.setAttribute("equipmentList", equipment.search(null, null));
        req.setAttribute("planData", data);
        req.setAttribute("defaultDueDate", LocalDate.now().plusDays(30));
        if (data != null) {
            req.setAttribute("checklistText", data.getChecklist().stream()
                    .map(item -> item.getItemText()).collect(java.util.stream.Collectors.joining("\n")));
        }
        render(req, resp, "preventive-plans/form",
                data == null ? "Create preventive plan" : "Edit preventive plan", "preventive");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        switch (sub(req)) {
            case "/save":
                String rawId = str(req, "id");
                Long planId = rawId == null || rawId.isBlank() ? null : idParam(req, "id");
                List<String> checklist = Arrays.stream(str(req, "checklist") == null
                                ? new String[0] : str(req, "checklist").split("\\R"))
                        .map(String::trim).filter(line -> !line.isEmpty()).toList();
                PreventiveMaintenancePlan saved = preventive.savePlan(planId, idParam(req, "equipmentId"),
                        userId(req), str(req, "name"), intParam(req, "frequencyDays", 0),
                        intParam(req, "durationMinutes", 0), dateParam(req, "nextDueDate"),
                        Boolean.parseBoolean(str(req, "active")), checklist);
                flash(req, "success", "Preventive maintenance plan saved");
                redirect(req, resp, "/preventive-plans");
                break;
            case "/active":
                Long id = idParam(req, "id");
                String active = str(req, "active");
                if (!"true".equals(active) && !"false".equals(active)) {
                    throw new IllegalArgumentException("Invalid active status");
                }
                preventive.setPlanActive(id, Boolean.parseBoolean(active));
                flash(req, "success", "Preventive maintenance plan updated");
                redirect(req, resp, "/preventive-plans");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
