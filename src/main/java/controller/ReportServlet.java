package controller;

import enums.Priority;
import enums.RoleName;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import service.EquipmentService;
import service.ReportFilter;
import service.ReportService;
import util.Lang;

/** Filterable maintenance reports (ADMIN, MANAGER). */
@WebServlet(name = "ReportServlet", urlPatterns = {"/reports", "/reports/*", "/technicians"})
public class ReportServlet extends BaseServlet {
    private final ReportService reports = new ReportService();
    private final EquipmentService equipment = new EquipmentService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        require(req, RoleName.ADMIN, RoleName.MANAGER);
        if (req.getServletPath().equals("/technicians")) {
            req.setAttribute("rows", reports.technicianWorkload());
            render(req, resp, "technicians", "Technicians", "technicians");
            return;
        }
        String path = req.getPathInfo();
        if (path != null && !path.equals("/") && !path.isBlank()) {
            ReportFilter filter = reportFilter(req);
            if (path.equals("/export.csv")) {
                resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
                resp.setContentType("text/csv; charset=UTF-8");
                resp.setHeader("Content-Disposition", attachment(filter, "csv"));
                resp.getWriter().write('\ufeff');
                reports.writeCsv(resp.getWriter(), filter);
                return;
            }
            if (path.equals("/export.pdf")) {
                resp.setContentType("application/pdf");
                resp.setHeader("Content-Disposition", attachment(filter, "pdf"));
                reports.writePdf(resp.getOutputStream(), filter);
                return;
            }
            if (path.equals("/export.xlsx")) {
                resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                resp.setHeader("Content-Disposition", attachment(filter, "xlsx"));
                reports.writeXlsx(resp.getOutputStream(), filter);
                return;
            }
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        ReportFilter filter = reportFilter(req);
        int page = intParam(req, "page", 1);
        ReportService.ReportData report = reports.report(filter, page);
        req.setAttribute("report", report);
        req.setAttribute("filter", filter);
        req.setAttribute("priorities", Priority.values());
        req.setAttribute("equipmentList", equipment.search(null, null));
        req.setAttribute("locations", reports.locations());
        req.setAttribute("technicians", reports.technicians());
        String query = filterQuery(filter);
        req.setAttribute("filterQuery", query);
        req.setAttribute("previousPageUrl", req.getContextPath() + "/reports?" + query
                + "&page=" + (report.getPageNumber() - 1));
        req.setAttribute("nextPageUrl", req.getContextPath() + "/reports?" + query
                + "&page=" + (report.getPageNumber() + 1));
        req.setAttribute("csvUrl", req.getContextPath() + "/reports/export.csv?" + query);
        req.setAttribute("pdfUrl", req.getContextPath() + "/reports/export.pdf?" + query);
        req.setAttribute("xlsxUrl", req.getContextPath() + "/reports/export.xlsx?" + query);
        render(req, resp, "reports", "Maintenance reports", "reports");
    }

    private static String attachment(ReportFilter filter, String extension) {
        return "attachment; filename=\"" + Lang.t("maintenix-report-{0}-to-{1}", filter.fromDate(), filter.toDate()) + "."
                + extension + "\"";
    }

    private ReportFilter reportFilter(HttpServletRequest req) {
        LocalDate to = dateParam(req, "toDate");
        LocalDate from = dateParam(req, "fromDate");
        if (to == null) {
            to = LocalDate.now();
        }
        if (from == null) {
            from = to.minusDays(29);
        }
        String rawPriority = str(req, "priority");
        Priority priority = enumOrNull(req, "priority", Priority.class);
        if (rawPriority != null && !rawPriority.isBlank() && priority == null) {
            throw new IllegalArgumentException("Select a valid priority");
        }
        String rawEquipment = str(req, "equipmentId");
        Long equipmentId = rawEquipment == null || rawEquipment.isBlank() ? null : idParam(req, "equipmentId");
        String rawTechnician = str(req, "technicianId");
        Long technicianId = rawTechnician == null || rawTechnician.isBlank()
                ? null : idParam(req, "technicianId");
        return new ReportFilter(from, to, equipmentId, str(req, "location"), technicianId, priority);
    }

    private static String filterQuery(ReportFilter filter) {
        List<String> parts = new ArrayList<>();
        parts.add(parameter("fromDate", filter.fromDate().toString()));
        parts.add(parameter("toDate", filter.toDate().toString()));
        if (filter.equipmentId() != null) parts.add(parameter("equipmentId", filter.equipmentId().toString()));
        if (filter.location() != null) parts.add(parameter("location", filter.location()));
        if (filter.technicianId() != null) parts.add(parameter("technicianId", filter.technicianId().toString()));
        if (filter.priority() != null) parts.add(parameter("priority", filter.priority().name()));
        return String.join("&", parts);
    }

    private static String parameter(String name, String value) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8) + "="
                + URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
