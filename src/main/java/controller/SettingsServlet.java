package controller;

import enums.Priority;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.ApplicationSettingsService;
import service.KnowledgeSettings;

@WebServlet(name = "SettingsServlet", urlPatterns = "/settings/*")
public class SettingsServlet extends BaseServlet {
    private final ApplicationSettingsService settings = new ApplicationSettingsService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN);
        if (!sub(req).isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        req.setAttribute("settings", settings.current());
        req.setAttribute("knowledge", settings.knowledge());
        req.setAttribute("priorities", Priority.values());
        render(req, resp, "settings", "Application settings", "settings");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN);
        if ("/knowledge".equals(sub(req))) {
            settings.updateKnowledge(new KnowledgeSettings(intParam(req, "minimumCases", 10),
                    intParam(req, "expertSupportPercent", 80), intParam(req, "halfLifeMonths", 0)));
            flash(req, "success", "Knowledge model settings saved");
            redirect(req, resp, "/settings");
            return;
        }
        if (!"/save".equals(sub(req))) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        settings.update(str(req, "organizationName"), str(req, "supportEmail"),
                enumOrNull(req, "defaultPriority", Priority.class),
                intParam(req, "criticalSlaHours", 4), intParam(req, "highSlaHours", 24),
                intParam(req, "mediumSlaHours", 72), intParam(req, "lowSlaHours", 168));
        flash(req, "success", "Application settings saved");
        redirect(req, resp, "/settings");
    }
}
