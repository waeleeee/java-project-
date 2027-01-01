package controller;

import entity.Solution;
import enums.RecurrenceAssessment;
import enums.ReviewStance;
import enums.RoleName;
import enums.SolutionStatus;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.CatalogueService;
import service.InsightService;
import service.OutcomeService;
import service.SolutionService;

/** Solution library, expert opinions and validation of repair results. Detailed rights are checked by the services. */
@WebServlet(name = "KnowledgeServlet", urlPatterns = "/knowledge/*")
public class KnowledgeServlet extends BaseServlet {
    private final SolutionService solutions = new SolutionService();
    private final OutcomeService outcomes = new OutcomeService();
    private final InsightService insights = new InsightService();
    private final CatalogueService catalogue = new CatalogueService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        switch (sub(req)) {
            case "":
                String q = str(req, "q");
                Long type = optionalId(req, "equipmentTypeId");
                String requested = req.getParameter("status");
                SolutionStatus status = requested == null ? SolutionStatus.PUBLISHED
                        : enumOrNull(req, "status", SolutionStatus.class);
                setPaginatedItems(req, solutions.search(q, type, status, role(req)));
                req.setAttribute("q", q);
                req.setAttribute("typeFilter", type);
                req.setAttribute("statusFilter", status);
                req.setAttribute("statuses", SolutionStatus.values());
                req.setAttribute("equipmentTypes", catalogue.types());
                render(req, resp, "knowledge/list", "Knowledge base", "knowledge");
                break;
            case "/solution":
                req.setAttribute("detail", solutions.detail(idParam(req, "id"), userId(req), role(req)));
                req.setAttribute("stances", ReviewStance.values());
                render(req, resp, "knowledge/solution", "Solution", "knowledge");
                break;
            case "/new":
                req.setAttribute("equipmentTypes", catalogue.types());
                req.setAttribute("causes", catalogue.causes());
                render(req, resp, "knowledge/form", "New solution", "knowledge");
                break;
            case "/edit":
                SolutionService.Detail detail = solutions.detail(idParam(req, "id"), userId(req), role(req));
                if (!detail.isCanEdit()) {
                    throw new util.AccessDeniedException("You cannot change this solution");
                }
                req.setAttribute("detail", detail);
                render(req, resp, "knowledge/form", "Edit solution", "knowledge");
                break;
            case "/validation":
                req.setAttribute("queue", outcomes.queue(userId(req), role(req)));
                render(req, resp, "knowledge/validation", "Validation", "knowledge");
                break;
            case "/insights":
                require(req, RoleName.ADMIN, RoleName.MANAGER);
                req.setAttribute("insights", insights.current(java.time.LocalDate.now()));
                render(req, resp, "knowledge/insights", "Knowledge insights", "knowledge");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        Long me = userId(req);
        RoleName role = role(req);
        Long id = optionalId(req, "id");
        switch (sub(req)) {
            case "/new":
                Solution created = solutions.create(optionalId(req, "equipmentTypeId"), optionalId(req, "causeId"),
                        str(req, "title"), str(req, "steps"), me, role);
                done(req, resp, "Draft saved", "/knowledge/solution?id=" + created.getId());
                break;
            case "/edit":
                Solution edited = solutions.edit(id, str(req, "title"), str(req, "steps"), me, role);
                done(req, resp, edited.getId().equals(id) ? "Solution updated"
                        : "New draft version created; the current version keeps its evidence until you publish this one",
                        "/knowledge/solution?id=" + edited.getId());
                break;
            case "/publish":
                solutions.publish(id, me, role);
                done(req, resp, "Solution published", "/knowledge/solution?id=" + id);
                break;
            case "/retire":
                solutions.retire(id, me, role);
                done(req, resp, "Solution retired", "/knowledge/solution?id=" + id);
                break;
            case "/review":
                solutions.review(id, enumOrNull(req, "stance", ReviewStance.class), str(req, "reason"), me, role);
                done(req, resp, "Your opinion was saved", "/knowledge/solution?id=" + id);
                break;
            case "/check":
                outcomes.recordCheck(id, str(req, "details"), me, role);
                done(req, resp, "Check recorded; the repair now counts as a full success", "/knowledge/validation");
                break;
            case "/rule":
                outcomes.rule(id, enumOrNull(req, "assessment", RecurrenceAssessment.class), str(req, "reason"), me, role);
                done(req, resp, "Ruling saved", "/knowledge/validation");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void done(HttpServletRequest req, HttpServletResponse resp, String message, String path) throws IOException {
        flash(req, "success", message);
        redirect(req, resp, path);
    }
}
