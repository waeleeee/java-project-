package controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.NotificationService;

@WebServlet(name = "NotificationServlet", urlPatterns = "/notifications")
public class NotificationServlet extends BaseServlet {
    private final NotificationService notifications = new NotificationService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("items", notifications.listFor(userId(req)));
        render(req, resp, "notifications", "Notifications", "notifications");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        notifications.markAllRead(userId(req));
        flash(req, "success", "All notifications marked as read");
        redirect(req, resp, "/notifications");
    }
}
