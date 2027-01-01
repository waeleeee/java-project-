package controller;

import entity.Notification;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import service.NotificationService;
import util.Lang;

@WebServlet(name = "NotificationUpdatesServlet", urlPatterns = "/notifications/updates")
public class NotificationUpdatesServlet extends BaseServlet {
    private static final int MAX_BATCH = 20;
    private final NotificationService notifications = new NotificationService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        long afterId = 0;
        String value = req.getParameter("afterId");
        if (value != null && !value.isBlank()) {
            try {
                afterId = Long.parseLong(value);
            } catch (NumberFormatException e) {
                resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid afterId");
                return;
            }
        }
        if (afterId < 0) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid afterId");
            return;
        }

        Long currentUserId = userId(req);
        List<Notification> items = notifications.after(currentUserId, afterId, MAX_BATCH);
        StringBuilder json = new StringBuilder("{\"items\":[");
        for (int i = 0; i < items.size(); i++) {
            Notification item = items.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"id\":").append(item.getId())
                    .append(",\"title\":").append(quoteJson(Lang.current().message(item.getTitle())))
                    .append(",\"message\":").append(quoteJson(Lang.current().message(item.getMessage())))
                    .append(",\"targetPath\":").append(quoteJson(item.getTargetPath()))
                    .append('}');
        }
        json.append("],\"unreadCount\":").append(notifications.unreadCount(currentUserId)).append('}');

        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        resp.getWriter().write(json.toString());
    }

    static String quoteJson(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder quoted = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"':
                    quoted.append("\\\"");
                    break;
                case '\\':
                    quoted.append("\\\\");
                    break;
                case '\b':
                    quoted.append("\\b");
                    break;
                case '\f':
                    quoted.append("\\f");
                    break;
                case '\n':
                    quoted.append("\\n");
                    break;
                case '\r':
                    quoted.append("\\r");
                    break;
                case '\t':
                    quoted.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        quoted.append("\\u");
                        for (int shift = 12; shift >= 0; shift -= 4) {
                            quoted.append("0123456789abcdef".charAt((character >> shift) & 0xf));
                        }
                    } else {
                        quoted.append(character);
                    }
            }
        }
        return quoted.append('"').toString();
    }
}
