package controller;

import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.CatalogueService;

/** Lists used by the knowledge module. Managers maintain them; only administrators designate experts. */
@WebServlet(name = "CatalogueServlet", urlPatterns = "/catalogue/*")
public class CatalogueServlet extends BaseServlet {
    private final CatalogueService catalogue = new CatalogueService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        if (!sub(req).isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        req.setAttribute("types", catalogue.types());
        req.setAttribute("symptoms", catalogue.symptoms());
        req.setAttribute("causes", catalogue.causes());
        req.setAttribute("experts", catalogue.experts());
        req.setAttribute("possibleExperts", catalogue.possibleExperts());
        render(req, resp, "knowledge/catalogue", "Knowledge lists", "knowledge");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        Long id = optionalId(req, "id");
        switch (sub(req)) {
            case "/type" -> catalogue.saveType(id, str(req, "name"), intParam(req, "observationDays", 14));
            case "/symptom" -> catalogue.saveSymptom(id, str(req, "name"), str(req, "phenomenon"));
            case "/cause" -> catalogue.saveCause(id, str(req, "name"), str(req, "description"));
            case "/expert" -> {
                require(req, RoleName.ADMIN);
                catalogue.addExpert(idParam(req, "userId"), idParam(req, "equipmentTypeId"));
            }
            case "/remove-expert" -> {
                require(req, RoleName.ADMIN);
                catalogue.removeExpert(idParam(req, "id"));
            }
            default -> {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
        }
        flash(req, "success", "Knowledge lists updated");
        redirect(req, resp, "/catalogue");
    }
}
