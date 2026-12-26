package service;

import entity.MaintenanceRequest;
import entity.User;
import enums.RoleName;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import repository.ReportRepository;
import repository.UserRepository;
import util.Db;

public class ReportService {
    private static final int PAGE_SIZE = 25;
    private static final int EXPORT_BATCH_SIZE = 250;
    private static final int BREAKDOWN_PAGE_SIZE = 100;
    private final ReportRepository repository = new ReportRepository();
    private final UserRepository users = new UserRepository();

    public static class WorkloadRow {
        private final User technician;
        private final long open;
        private final long completed;

        public WorkloadRow(User technician, long open, long completed) {
            this.technician = technician;
            this.open = open;
            this.completed = completed;
        }

        public User getTechnician() { return technician; }
        public long getOpen() { return open; }
        public long getCompleted() { return completed; }
    }

    public static class TechnicianUtilization {
        private final User technician;
        private final long scheduledMinutes;
        private final Double utilizationPercent;
        private final Double previousUtilizationPercent;

        public TechnicianUtilization(User technician, long scheduledMinutes, Double utilizationPercent,
                                     Double previousUtilizationPercent) {
            this.technician = technician;
            this.scheduledMinutes = scheduledMinutes;
            this.utilizationPercent = utilizationPercent;
            this.previousUtilizationPercent = previousUtilizationPercent;
        }

        public User getTechnician() { return technician; }
        public long getScheduledMinutes() { return scheduledMinutes; }
        public double getScheduledHours() { return scheduledMinutes / 60.0; }
        public Double getUtilizationPercent() { return utilizationPercent; }
        public Double getPreviousUtilizationPercent() { return previousUtilizationPercent; }
    }

    public static class ReportData {
        private final ReportFilter filter;
        private final ReportKpis.Metrics metrics;
        private final ReportKpis.Metrics previousMetrics;
        private final List<ReportRepository.EquipmentAggregate> equipmentMetrics;
        private final List<TechnicianUtilization> technicianMetrics;
        private final List<MaintenanceRequest> requests;
        private final long totalRequests;
        private final int pageNumber;
        private final int totalPages;

        public ReportData(ReportFilter filter, ReportKpis.Metrics metrics,
                          ReportKpis.Metrics previousMetrics,
                          List<ReportRepository.EquipmentAggregate> equipmentMetrics,
                          List<TechnicianUtilization> technicianMetrics,
                          List<MaintenanceRequest> requests, long totalRequests,
                          int pageNumber, int totalPages) {
            this.filter = filter;
            this.metrics = metrics;
            this.previousMetrics = previousMetrics;
            this.equipmentMetrics = equipmentMetrics;
            this.technicianMetrics = technicianMetrics;
            this.requests = requests;
            this.totalRequests = totalRequests;
            this.pageNumber = pageNumber;
            this.totalPages = totalPages;
        }

        public ReportFilter getFilter() { return filter; }
        public ReportKpis.Metrics getMetrics() { return metrics; }
        public ReportKpis.Metrics getPreviousMetrics() { return previousMetrics; }
        public List<ReportRepository.EquipmentAggregate> getEquipmentMetrics() { return equipmentMetrics; }
        public List<TechnicianUtilization> getTechnicianMetrics() { return technicianMetrics; }
        public List<MaintenanceRequest> getRequests() { return requests; }
        public long getTotalRequests() { return totalRequests; }
        public int getPageNumber() { return pageNumber; }
        public int getTotalPages() { return totalPages; }
        public boolean isHasPreviousPage() { return pageNumber > 1; }
        public boolean isHasNextPage() { return pageNumber < totalPages; }
    }

    public ReportData report(ReportFilter filter, int requestedPage) {
        if (filter == null) {
            throw new IllegalArgumentException("Report filters are required");
        }
        long total = Db.read(() -> repository.countRequests(filter));
        int totalPages = Math.max(1, (int) ((total + PAGE_SIZE - 1) / PAGE_SIZE));
        int page = Math.min(Math.max(requestedPage, 1), totalPages);
        List<MaintenanceRequest> requestPage = Db.read(
                () -> repository.findRequestPage(filter, (page - 1) * PAGE_SIZE, PAGE_SIZE));
        List<ReportRepository.EquipmentAggregate> equipmentMetrics = Db.read(
                () -> repository.equipmentBreakdown(filter, 0, BREAKDOWN_PAGE_SIZE));
        return new ReportData(filter, metricsFor(filter), metricsFor(filter.previousPeriod()),
                equipmentMetrics, technicianMetrics(filter), requestPage, total, page, totalPages);
    }

    public List<WorkloadRow> technicianWorkload() {
        return Db.read(() -> {
            Map<Long, ReportRepository.WorkloadCounts> counts = new HashMap<>();
            for (ReportRepository.WorkloadCounts row : repository.workloadCounts()) {
                counts.put(row.getTechnicianId(), row);
            }
            List<WorkloadRow> rows = new ArrayList<>();
            for (User technician : users.findByRole(RoleName.TECHNICIAN)) {
                ReportRepository.WorkloadCounts row = counts.get(technician.getId());
                rows.add(new WorkloadRow(technician, row == null ? 0 : row.getOpen(),
                        row == null ? 0 : row.getCompleted()));
            }
            return rows;
        });
    }

    public List<User> technicians() {
        return Db.read(() -> users.findByRole(RoleName.TECHNICIAN));
    }

    public List<String> locations() {
        return Db.read(() -> repository.locations());
    }

    public void writeCsv(Writer output, ReportFilter filter) throws IOException {
        ReportKpis.Metrics metrics = metricsFor(filter);
        ReportKpis.Metrics previous = metricsFor(filter.previousPeriod());
        writeCsvRow(output, "From date", filter.fromDate().toString());
        writeCsvRow(output, "To date", filter.toDate().toString());
        writeCsvRow(output, "Filters", filterDescription(filter));
        output.write("\r\n");
        writeCsvRow(output, "Metric", "Current period", "Previous period");
        writeCsvRow(output, "Backlog", Long.toString(metrics.getBacklog()), Long.toString(previous.getBacklog()));
        writeCsvRow(output, "MTTR (minutes)", format(metrics.getMttrMinutes()), format(previous.getMttrMinutes()));
        writeCsvRow(output, "Response time (minutes)", format(metrics.getResponseMinutes()),
                format(previous.getResponseMinutes()));
        writeCsvRow(output, "SLA compliance (%)", format(metrics.getSlaCompliancePercent()),
                format(previous.getSlaCompliancePercent()));
        writeCsvRow(output, "Preventive requests (%)", format(metrics.getPreventiveRatioPercent()),
                format(previous.getPreventiveRatioPercent()));
        writeCsvRow(output, "Failures", Long.toString(metrics.getFailures()), Long.toString(previous.getFailures()));
        writeCsvRow(output, "Downtime (hours)", format(metrics.getDowntimeHours()),
                format(previous.getDowntimeHours()));
        writeCsvRow(output, "Technician utilization (%)", format(metrics.getTechnicianUtilizationPercent()),
                format(previous.getTechnicianUtilizationPercent()));
        output.write("\r\n");
        writeCsvRow(output, "Equipment", "Location", "Failures", "Downtime (hours)");
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            int pageOffset = offset;
            List<ReportRepository.EquipmentAggregate> page = Db.read(
                    () -> repository.equipmentBreakdown(filter, pageOffset, EXPORT_BATCH_SIZE));
            for (ReportRepository.EquipmentAggregate metric : page) {
                writeCsvRow(output, metric.getName(), metric.getLocation(), Long.toString(metric.getFailures()),
                        format(metric.getDowntimeHours()));
            }
            if (page.size() < EXPORT_BATCH_SIZE) {
                break;
            }
        }
        output.write("\r\n");
        writeCsvRow(output, "Technician", "Scheduled hours", "Utilization (%)", "Previous utilization (%)");
        for (TechnicianUtilization metric : technicianMetrics(filter)) {
            writeCsvRow(output, metric.getTechnician().getFullName(), format(metric.getScheduledHours()),
                    format(metric.getUtilizationPercent()), format(metric.getPreviousUtilizationPercent()));
        }
        output.write("\r\n");
        writeCsvRow(output, "Request ID", "Title", "Equipment", "Location", "Priority",
                "Status", "Requester", "Created", "Preventive", "SLA due");
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MaintenanceRequest> page = requestPage(filter, offset, EXPORT_BATCH_SIZE);
            for (MaintenanceRequest request : page) {
                writeCsvRow(output, Long.toString(request.getId()), request.getTitle(),
                        request.getEquipment().getName(), request.getEquipment().getLocation(),
                        request.getPriority().name(), request.getStatus().name(),
                        request.getRequester().getFullName(), request.getCreatedAtText(),
                        Boolean.toString(request.isPreventive()), request.getSlaDueAtText());
            }
            if (page.size() < EXPORT_BATCH_SIZE) {
                break;
            }
        }
        output.flush();
    }

    public void writePdf(OutputStream output, ReportFilter filter) throws IOException {
        ReportData summary = report(filter, 1);
        try (PDDocument document = new PDDocument()) {
            PdfPages pages = new PdfPages(document);
            pages.add("MAINTENIX maintenance report");
            pages.add("Request cohort: " + filter.fromDate() + " through " + filter.toDate());
            pages.add("Filters: " + filterDescription(filter));
            pages.add("");
            pages.add("KPIs (current period; previous period in parentheses)");
            pages.add("Backlog: " + summary.getMetrics().getBacklog()
                    + " (" + summary.getPreviousMetrics().getBacklog() + ")");
            pages.add("MTTR minutes: " + format(summary.getMetrics().getMttrMinutes())
                    + " (" + format(summary.getPreviousMetrics().getMttrMinutes()) + ")");
            pages.add("Response minutes: " + format(summary.getMetrics().getResponseMinutes())
                    + " (" + format(summary.getPreviousMetrics().getResponseMinutes()) + ")");
            pages.add("SLA compliance percent: " + format(summary.getMetrics().getSlaCompliancePercent())
                    + " (" + format(summary.getPreviousMetrics().getSlaCompliancePercent()) + ")");
            pages.add("Preventive ratio percent: " + format(summary.getMetrics().getPreventiveRatioPercent())
                    + " (" + format(summary.getPreviousMetrics().getPreventiveRatioPercent()) + ")");
            pages.add("Failures: " + summary.getMetrics().getFailures()
                    + " (" + summary.getPreviousMetrics().getFailures() + ")");
            pages.add("Downtime hours: " + format(summary.getMetrics().getDowntimeHours())
                    + " (" + format(summary.getPreviousMetrics().getDowntimeHours()) + ")");
            pages.add("Average technician utilization percent: "
                    + format(summary.getMetrics().getTechnicianUtilizationPercent())
                    + " (" + format(summary.getPreviousMetrics().getTechnicianUtilizationPercent()) + ")");
            pages.add("");
            pages.add("Equipment failures and downtime");
            if (summary.getEquipmentMetrics().isEmpty()) {
                pages.add("No equipment data for the selected filters.");
            }
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                int pageOffset = offset;
                List<ReportRepository.EquipmentAggregate> equipmentPage = Db.read(
                        () -> repository.equipmentBreakdown(filter, pageOffset, EXPORT_BATCH_SIZE));
                for (ReportRepository.EquipmentAggregate metric : equipmentPage) {
                    pages.add(metric.getName() + " | " + metric.getLocation() + " | failures "
                            + metric.getFailures() + " | downtime hours " + format(metric.getDowntimeHours()));
                }
                if (equipmentPage.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            pages.add("");
            pages.add("Technician utilization");
            for (TechnicianUtilization metric : summary.getTechnicianMetrics()) {
                pages.add(metric.getTechnician().getFullName() + " | scheduled hours "
                        + format(metric.getScheduledHours()) + " | utilization percent "
                        + format(metric.getUtilizationPercent()));
            }
            pages.add("");
            pages.add("Filtered requests (" + summary.getTotalRequests() + ")");
            pages.add("ID | Title | Equipment | Priority | Status | Created");
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                List<MaintenanceRequest> page = requestPage(filter, offset, EXPORT_BATCH_SIZE);
                for (MaintenanceRequest request : page) {
                    pages.add("#" + request.getId() + " | " + request.getTitle() + " | "
                            + request.getEquipment().getName() + " | " + request.getPriority() + " | "
                            + request.getStatus() + " | " + request.getCreatedAtText());
                }
                if (page.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            pages.finish();
            document.save(output);
        }
    }

    private ReportKpis.Metrics metricsFor(ReportFilter filter) {
        ReportKpis.Raw raw = Db.read(() -> repository.aggregates(filter));
        Double mttr = Db.read(() -> repository.averageMttrMinutes(filter));
        Double response = Db.read(() -> repository.averageResponseMinutes(filter));
        Map<Long, Long> scheduled = Db.read(() -> repository.scheduledMinutesByTechnician(filter));
        List<User> technicians = techniciansForFilter(filter);
        double utilizationTotal = 0;
        int utilizationCount = 0;
        for (User technician : technicians) {
            utilizationTotal += ReportKpis.technicianUtilizationPercent(
                    scheduled.getOrDefault(technician.getId(), 0L), filter.periodDays());
            utilizationCount++;
        }
        double averageUtilization = utilizationCount == 0 ? Double.NaN : utilizationTotal / utilizationCount;
        return ReportKpis.calculate(raw, mttr, response, averageUtilization);
    }

    private List<TechnicianUtilization> technicianMetrics(ReportFilter filter) {
        List<User> technicians = techniciansForFilter(filter);
        Map<Long, Long> current = Db.read(() -> repository.scheduledMinutesByTechnician(filter));
        Map<Long, Long> previous = Db.read(
                () -> repository.scheduledMinutesByTechnician(filter.previousPeriod()));
        List<TechnicianUtilization> rows = new ArrayList<>();
        for (User technician : technicians) {
            long minutes = current.getOrDefault(technician.getId(), 0L);
            long priorMinutes = previous.getOrDefault(technician.getId(), 0L);
            rows.add(new TechnicianUtilization(technician, minutes,
                    ReportKpis.technicianUtilizationPercent(minutes, filter.periodDays()),
                    ReportKpis.technicianUtilizationPercent(priorMinutes, filter.periodDays())));
        }
        return rows;
    }

    private List<User> techniciansForFilter(ReportFilter filter) {
        List<User> technicians = technicians();
        if (filter.technicianId() == null) {
            return technicians;
        }
        return technicians.stream().filter(user -> user.getId().equals(filter.technicianId())).toList();
    }

    private List<MaintenanceRequest> requestPage(ReportFilter filter, int offset, int limit) {
        return Db.read(() -> repository.findRequestPage(filter, offset, limit));
    }

    private static String filterDescription(ReportFilter filter) {
        return "equipment=" + value(filter.equipmentId()) + ", location=" + value(filter.location())
                + ", technician=" + value(filter.technicianId()) + ", priority=" + value(filter.priority());
    }

    private static String value(Object value) {
        return value == null ? "all" : value.toString();
    }

    private static String format(Double value) {
        return value == null ? "n/a" : String.format(Locale.ROOT, "%.2f", value);
    }

    private static void writeCsvRow(Writer output, String... fields) throws IOException {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) output.write(',');
            String value = safeCsvValue(fields[i]);
            output.write('"');
            output.write(value.replace("\"", "\"\""));
            output.write('"');
        }
        output.write("\r\n");
    }

    private static String safeCsvValue(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.stripLeading();
        if (!trimmed.isEmpty() && "=+-@\t\r".indexOf(trimmed.charAt(0)) >= 0) {
            return "'" + value;
        }
        return value;
    }

    private static class PdfPages {
        private static final int LINES_PER_PAGE = 47;
        private final PDDocument document;
        private final List<String> lines = new ArrayList<>();

        private PdfPages(PDDocument document) {
            this.document = document;
        }

        private void add(String line) throws IOException {
            for (String wrapped : wrap(printable(line), 105)) {
                lines.add(wrapped);
                if (lines.size() == LINES_PER_PAGE) {
                    flush();
                }
            }
        }

        private void finish() throws IOException {
            if (!lines.isEmpty()) {
                flush();
            }
        }

        private void flush() throws IOException {
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
                content.setLeading(14);
                content.newLineAtOffset(42, 748);
                for (String line : lines) {
                    content.showText(line);
                    content.newLine();
                }
                content.endText();
            }
            lines.clear();
        }

        private static String printable(String input) {
            String normalized = Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            return normalized.replaceAll("[^\\x20-\\x7E]", "?");
        }

        private static List<String> wrap(String text, int maxLength) {
            List<String> wrapped = new ArrayList<>();
            if (text.isEmpty()) {
                wrapped.add("");
                return wrapped;
            }
            for (int start = 0; start < text.length(); start += maxLength) {
                wrapped.add(text.substring(start, Math.min(text.length(), start + maxLength)));
            }
            return wrapped;
        }
    }
}
