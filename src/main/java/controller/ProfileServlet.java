package controller;

import entity.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import security.SecurityService;
import service.UserService;

/** Every signed-in user can see their account and change their own password. */
@WebServlet(name = "ProfileServlet", urlPatterns = "/profile")
public class ProfileServlet extends BaseServlet {
    private final UserService users = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("account", users.get(userId(req)));
        render(req, resp, "profile", "My account", "profile");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User updated = users.changePassword(userId(req), req.getParameter("currentPassword"),
                req.getParameter("newPassword"), req.getParameter("confirmPassword"), req.getRemoteAddr());
        req.changeSessionId();
        SecurityService.startSession(req.getSession(false), updated);
        flash(req, "success", "Password changed. Other devices were signed out.");
        redirect(req, resp, "/profile");
    }
}
