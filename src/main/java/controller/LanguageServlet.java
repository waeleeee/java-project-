package controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Collections;
import security.AuthFilter;
import service.AssistantChat;
import util.Lang;

/** Switches between English and French. The choice stays on this browser, before and after signing in. */
@WebServlet(name = "LanguageServlet", urlPatterns = "/language")
public class LanguageServlet extends BaseServlet {
    private static final int ONE_YEAR = 365 * 24 * 60 * 60;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Cookie cookie = new Cookie(AuthFilter.LANGUAGE_COOKIE, Lang.named(req.getParameter("to")).getCode());
        cookie.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
        cookie.setMaxAge(ONE_YEAR);
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        resp.addCookie(cookie);
        greetAgain(req.getSession(false));
        resp.sendRedirect(backUrl(req));
    }

    /** A conversation that only holds the first words of the assistant starts again in the new language. */
    private static void greetAgain(HttpSession session) {
        if (session != null) {
            for (String name : Collections.list(session.getAttributeNames())) {
                if (session.getAttribute(name) instanceof AssistantChat chat && chat.getLines().size() < 2) {
                    session.removeAttribute(name);
                }
            }
        }
    }
}
