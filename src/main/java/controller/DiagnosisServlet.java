package controller;

import enums.HypothesisStatus;
import enums.ImmediateResult;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import service.CatalogueService;
import service.DiagnosisService;

/** One page per request: symptoms, possible causes, similar cases and the fixes that were tried. */
@WebServlet(name = "DiagnosisServlet", urlPatterns = "/diagnosis/*")
public class DiagnosisServlet extends BaseServlet {
    private static final String SYMPTOM = "symptom_";
    private final DiagnosisService diagnosis = new DiagnosisService();
    private final CatalogueService catalogue = new CatalogueService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER, RoleName.TECHNICIAN);
        if (!sub(req).isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Long requestId = idParam(req, "id");
        req.setAttribute("view", diagnosis.view(requestId, userId(req), role(req)));
        req.setAttribute("causes", catalogue.causes());
        req.setAttribute("results", ImmediateResult.values());
        render(req, resp, "knowledge/diagnosis", "Diagnosis of request #" + requestId, "interventions");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.TECHNICIAN);
        Long requestId = idParam(req, "id");
        Long me = userId(req);
        String message;
        switch (sub(req)) {
            case "/symptoms":
                diagnosis.saveObservations(requestId, observations(req), me);
                message = "Symptoms saved";
                break;
            case "/cause":
                diagnosis.suspect(requestId, optionalId(req, "causeId"), str(req, "newCause"), me);
                message = "Possible cause added";
                break;
            case "/conclude":
                diagnosis.concludeCause(idParam(req, "hypothesisId"),
                        enumOrNull(req, "conclusion", HypothesisStatus.class), str(req, "checkPerformed"),
                        req.getParameter("primary") != null, me);
                message = "Cause updated";
                break;
            case "/attempt":
                diagnosis.recordAttempt(requestId, optionalId(req, "solutionId"), optionalId(req, "causeId"),
                        str(req, "newTitle"), str(req, "newSteps"), enumOrNull(req, "result", ImmediateResult.class),
                        str(req, "checkPerformed"), me, role(req));
                message = "Repair recorded. It becomes evidence only after its result is validated.";
                break;
            case "/remove-attempt":
                diagnosis.removeAttempt(idParam(req, "attemptId"), me);
                message = "Repair removed";
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
        }
        flash(req, "success", message);
        redirect(req, resp, "/diagnosis?id=" + requestId);
    }

    private static Map<Long, Boolean> observations(HttpServletRequest req) {
        Map<Long, Boolean> states = new HashMap<>();
        for (Map.Entry<String, String[]> parameter : req.getParameterMap().entrySet()) {
            String value = parameter.getValue()[0];
            if (parameter.getKey().startsWith(SYMPTOM) && ("present".equals(value) || "absent".equals(value))) {
                try {
                    states.put(Long.valueOf(parameter.getKey().substring(SYMPTOM.length())), "present".equals(value));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Select symptoms from the list");
                }
            }
        }
        return states;
    }
}
