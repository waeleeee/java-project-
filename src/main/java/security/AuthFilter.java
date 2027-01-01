package security;

import entity.User;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import service.UserService;

/**
 * Authentication + CSRF filter for the whole application.
 * Public: /login and /assets/*. Every POST (except login) must carry the session's _csrf token.
 */
@WebFilter(urlPatterns = "/*")
public class AuthFilter implements Filter {
    private final UserService users = new UserService();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "DENY");
        resp.setHeader("Referrer-Policy", "same-origin");

        String path = req.getServletPath();
        boolean isLogin = "/login".equals(path);
        boolean isAsset = path.startsWith("/assets/");
        if (isAsset) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(false);
        boolean loggedIn = AccessPolicy.isLoggedIn(session);
        if (loggedIn) {
            Long userId = AccessPolicy.userId(session);
            User currentUser = users.findAuthenticationUser(userId);
            if (!refreshAuthenticatedSession(session, currentUser)) {
                session = null;
                loggedIn = false;
            }
        }

        if (!loggedIn && !isLogin) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        if (loggedIn) {
            resp.setHeader("Cache-Control", "no-store");
        }
        if (!isLogin && "POST".equalsIgnoreCase(req.getMethod())) {
            Object expected = session.getAttribute("csrf");
            String sent = req.getParameter("_csrf");
            if (expected == null || sent == null || !expected.equals(sent)) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    static boolean refreshAuthenticatedSession(HttpSession session, User currentUser) {
        Object credential = session.getAttribute(SecurityService.CREDENTIAL);
        if (currentUser == null || !currentUser.isEnabled()
                || (credential != null && !credential.equals(currentUser.getPassword()))) {
            session.invalidate();
            return false;
        }
        SecurityService.refreshSessionIdentity(session, currentUser);
        return true;
    }
}
