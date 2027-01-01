package controller;

import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import security.AccessPolicy;
import service.ApplicationSettingsService;
import service.NotificationService;
import util.AccessDeniedException;
import util.ConflictException;
import util.Lang;
import util.NotFoundException;
import util.Page;

/** Shared helpers: view rendering, flash messages, parameter parsing and error mapping. */
public abstract class BaseServlet extends HttpServlet {
    private final NotificationService notificationService = new NotificationService();
    private final ApplicationSettingsService applicationSettings = new ApplicationSettingsService();
    private static final String[] FORM_FIELDS = {
            "available", "criticalSlaHours", "defaultPriority", "decision", "description", "durationMinutes",
            "email", "equipmentId", "firstName",
            "lastName", "location", "name", "notes", "organizationName", "priority", "progress", "purchaseDate",
            "reason", "role", "scheduledDate", "serialNumber", "specialty", "status", "supportEmail",
            "technicianId", "title", "username", "workPerformed", "highSlaHours", "mediumSlaHours",
            "lowSlaHours", "requiredSpecialty", "endDate", "startDate", "active", "checklist", "frequencyDays",
            "nextDueDate", "cause", "caption", "causeId", "checkPerformed", "details", "equipmentTypeId", "newCause", "newSteps",
            "newTitle", "occurredOn", "result", "solutionId", "steps"
    };

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        try {
            super.service(req, resp);
        } catch (ConflictException e) {
            if ("POST".equalsIgnoreCase(req.getMethod())) {
                flash(req, "error", e.getMessage());
                String back = backUrl(req);
                rememberFormValues(req, back);
                resp.sendRedirect(back);
            } else {
                resp.sendError(HttpServletResponse.SC_CONFLICT, e.getMessage());
            }
        } catch (AccessDeniedException e) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (NotFoundException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            if ("POST".equalsIgnoreCase(req.getMethod())) {
                flash(req, "error", e.getMessage());
                String back = backUrl(req);
                rememberFormValues(req, back);
                resp.sendRedirect(back);
            } else {
                resp.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            }
        }
    }

    // ---- session identity -------------------------------------------------
    protected Long userId(HttpServletRequest req) {
        return AccessPolicy.userId(req.getSession(false));
    }

    protected RoleName role(HttpServletRequest req) {
        return AccessPolicy.role(req.getSession(false));
    }

    protected void require(HttpServletRequest req, RoleName... allowed) {
        AccessPolicy.require(req.getSession(false), allowed);
    }

    // ---- rendering --------------------------------------------------------
    protected void render(HttpServletRequest req, HttpServletResponse resp, String view, String title, String active)
            throws ServletException, IOException {
        HttpSession s = req.getSession(false);
        if (s != null) {
            for (String type : new String[] {"error", "success"}) {
                Object msg = s.getAttribute("flash_" + type);
                if (msg != null) {
                    req.setAttribute("flash_" + type, Lang.current().message(msg.toString()));
                    s.removeAttribute("flash_" + type);
                }
            }
            if (AccessPolicy.isLoggedIn(s)) {
                Long currentUserId = userId(req);
                req.setAttribute("currentUserId", currentUserId);
                req.setAttribute("unreadCount", notificationService.unreadCount(currentUserId));
                req.setAttribute("notificationCursor", notificationService.latestId(currentUserId));
                req.setAttribute("applicationSettings", applicationSettings.current());
            }
            restoreFormValues(req, s);
        }
        req.setAttribute("pageTitle", Lang.current().message(title));
        req.setAttribute("active", active);
        req.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(req, resp);
    }

    protected void flash(HttpServletRequest req, String type, String message) {
        req.getSession(true).setAttribute("flash_" + type, message);
    }

    protected void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }

    protected <T> void setPaginatedItems(HttpServletRequest req, java.util.List<T> items) {
        setPaginatedItems(req, items, 10);
    }

    protected <T> void setPaginatedItems(HttpServletRequest req, java.util.List<T> items, int pageSize) {
        Page<T> page = Page.of(items, req.getParameter("page"), pageSize);
        req.setAttribute("items", page.getItems());
        req.setAttribute("pageNumber", page.getPageNumber());
        req.setAttribute("totalPages", page.getTotalPages());
        req.setAttribute("totalItems", page.getTotalItems());
        if (page.getPageNumber() > 1) {
            req.setAttribute("previousPageUrl", pageUrl(req, page.getPageNumber() - 1));
        }
        if (page.getPageNumber() < page.getTotalPages()) {
            req.setAttribute("nextPageUrl", pageUrl(req, page.getPageNumber() + 1));
        }
    }

    private String pageUrl(HttpServletRequest req, int page) {
        Map<String, String[]> parameters = new TreeMap<>(req.getParameterMap());
        ArrayList<String> query = new ArrayList<>();
        for (Map.Entry<String, String[]> entry : parameters.entrySet()) {
            if (!"page".equals(entry.getKey())) {
                for (String value : entry.getValue()) {
                    query.add(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "="
                            + URLEncoder.encode(value, StandardCharsets.UTF_8));
                }
            }
        }
        query.add("page=" + page);
        return req.getRequestURI() + "?" + String.join("&", query);
    }

    /** Same-site return URL taken from the Referer header (path only), else the dashboard. */
    protected String backUrl(HttpServletRequest req) {
        String ref = req.getHeader("Referer");
        if (ref != null) {
            try {
                URI u = URI.create(ref);
                if (u.getHost() != null && u.getHost().equals(req.getServerName()) && u.getPath() != null
                        && u.getPath().startsWith(req.getContextPath() + "/")) {
                    return u.getPath() + (u.getRawQuery() != null ? "?" + u.getRawQuery() : "");
                }
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return req.getContextPath() + "/dashboard";
    }

    private void rememberFormValues(HttpServletRequest req, String back) {
        HttpSession session = req.getSession(true);
        Map<String, String> values = new LinkedHashMap<>();
        for (String field : FORM_FIELDS) {
            String value = req.getParameter(field);
            if (value != null && value.length() <= 2000) {
                values.put(field, value);
            }
        }
        if (!values.isEmpty()) {
            session.setAttribute("flash_form_values", values);
            session.setAttribute("flash_form_target", URI.create(back).getPath());
        }
    }

    private void restoreFormValues(HttpServletRequest req, HttpSession session) {
        String target = (String) session.getAttribute("flash_form_target");
        if (target == null) {
            return;
        }
        if (target.equals(req.getRequestURI())) {
            req.setAttribute("formValues", session.getAttribute("flash_form_values"));
        }
        session.removeAttribute("flash_form_target");
        session.removeAttribute("flash_form_values");
    }

    // ---- parameters -------------------------------------------------------
    protected String sub(HttpServletRequest req) {
        String p = req.getPathInfo();
        return (p == null || p.equals("/")) ? "" : p;
    }

    protected Long idParam(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        try {
            return Long.valueOf(v == null ? "" : v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid or missing " + name);
        }
    }

    /** Like idParam, but a blank value means "nothing selected". */
    protected Long optionalId(HttpServletRequest req, String name) {
        String value = req.getParameter(name);
        return value == null || value.isBlank() ? null : idParam(req, name);
    }

    protected <E extends Enum<E>> E enumOrNull(HttpServletRequest req, String name, Class<E> type) {
        String v = req.getParameter(name);
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, v.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    protected LocalDate dateParam(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(v.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date");
        }
    }

    protected String str(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? null : v.trim();
    }

    protected int intParam(HttpServletRequest req, String name, int defaultValue) {
        String value = str(req, name);
        if (value == null || value.isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a number");
        }
    }
}
