package controller;

import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.EquipmentService;
import service.ReportService;

/** Reports and technician overview (ADMIN, MANAGER). */
@WebServlet(name = "ReportServlet", urlPatterns = {"/reports", "/technicians"})
public class ReportServlet extends BaseServlet {
    private final ReportService reports = new ReportService();
    private final EquipmentService equipment = new EquipmentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        if (req.getServletPath().equals("/technicians")) {
            req.setAttribute("rows", reports.technicianWorkload());
            render(req, resp, "technicians", "Technicians", "technicians");
            return;
        }
        req.setAttribute("byStatus", reports.requestsByStatus());
        req.setAttribute("byPriority", reports.requestsByPriority());
        req.setAttribute("workload", reports.technicianWorkload());
        req.setAttribute("completed", reports.completedInterventions());
        req.setAttribute("equipmentList", equipment.search(null, null));
        String eid = req.getParameter("equipmentId");
        if (eid != null && !eid.isBlank()) {
            Long id = idParam(req, "equipmentId");
            req.setAttribute("selectedEquipment", equipment.get(id));
            req.setAttribute("history", equipment.historyOf(id));
        }
        render(req, resp, "reports", "Reports", "reports");
    }
}
