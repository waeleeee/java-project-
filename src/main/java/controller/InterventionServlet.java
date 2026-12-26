package controller;

import entity.Intervention;
import enums.RequestStatus;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.InterventionService;

/** Interventions: staff see all, technicians see and update only their own. */
@WebServlet(name = "InterventionServlet", urlPatterns = "/interventions/*")
public class InterventionServlet extends BaseServlet {
    private final InterventionService interventions = new InterventionService();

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
                req.setAttribute("canAct", role(req) == RoleName.TECHNICIAN
                        && (i.getStatus() == RequestStatus.ASSIGNED || i.getStatus() == RequestStatus.IN_PROGRESS));
                render(req, resp, "interventions/view", "Intervention #" + i.getId(), "interventions");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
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
