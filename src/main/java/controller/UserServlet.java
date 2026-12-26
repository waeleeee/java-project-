package controller;

import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import service.UserService;

/** User management (ADMIN only). */
@WebServlet(name = "UserServlet", urlPatterns = "/users/*")
public class UserServlet extends BaseServlet {
    private final UserService users = new UserService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN);
        req.setAttribute("roles", RoleName.values());
        switch (sub(req)) {
            case "":
                String q = str(req, "q");
                RoleName role = enumOrNull(req, "role", RoleName.class);
                setPaginatedItems(req, users.search(q, role));
                req.setAttribute("q", q);
                req.setAttribute("roleFilter", role);
                render(req, resp, "users/list", "Users", "users");
                break;
            case "/create":
                render(req, resp, "users/form", "New user", "users");
                break;
            case "/edit":
                req.setAttribute("u", users.get(idParam(req, "id")));
                render(req, resp, "users/form", "Edit user", "users");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN);
        boolean available = req.getParameter("available") != null;
        RoleName role = enumOrNull(req, "role", RoleName.class);
        switch (sub(req)) {
            case "/create":
                users.create(str(req, "username"), str(req, "email"), req.getParameter("password"), str(req, "firstName"),
                        str(req, "lastName"), role, str(req, "specialty"), available);
                flash(req, "success", "User created");
                redirect(req, resp, "/users");
                break;
            case "/edit":
                users.update(idParam(req, "id"), str(req, "username"), str(req, "email"), req.getParameter("password"),
                        str(req, "firstName"), str(req, "lastName"), role, str(req, "specialty"), available, userId(req));
                flash(req, "success", "User updated");
                redirect(req, resp, "/users");
                break;
            case "/toggle":
                boolean enable = "true".equals(req.getParameter("enable"));
                users.setEnabled(idParam(req, "id"), enable, userId(req));
                flash(req, "success", enable ? "User activated" : "User deactivated");
                redirect(req, resp, "/users");
                break;
            default:
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }
}
