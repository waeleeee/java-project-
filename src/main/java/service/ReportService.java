package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import entity.Equipment;
import entity.User;
import enums.RoleName;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.pdfbox.pdmodel.PDDocument;
import repository.EquipmentRepository;
import repository.ReportRepository;
import repository.UserRepository;
import util.Dates;
import util.Db;
import util.Lang;

public class ReportService {
    private static final int PAGE_SIZE = 25;
    private static final int EXPORT_BATCH_SIZE = 250;
    private static final int BREAKDOWN_PAGE_SIZE = 100;
    private final ReportRepository repository = new ReportRepository();
    private final EquipmentRepository equipment = new EquipmentRepository();
    private final UserRepository users = new UserRepository();
    private final ApplicationSettingsService settings = new ApplicationSettingsService();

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
        public List<String> getFindings() { return ReportFindings.of(metrics, previousMetrics, equipmentMetrics); }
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
        writeCsvRow(output, Stream.of("Request ID", "Title", "Machine", "Serial number", "Location", "Type", "Priority",
                "Status", "Requested by", "Created", "Deadline", "Technician", "Started", "Finished", "Work done")
                .map(Lang::t).toArray(String[]::new));
        for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
            List<MaintenanceRequest> page = requestPage(filter, offset, EXPORT_BATCH_SIZE);
            Map<Long, Intervention> work = latestWork(page);
            for (MaintenanceRequest request : page) {
                Intervention done = work.get(request.getId());
                writeCsvRow(output, Long.toString(request.getId()), Lang.current().written(request.getTitle()),
                        request.getEquipment().getName(), request.getEquipment().getSerialNumber(),
                        request.getEquipment().getLocation(), Lang.t(request.isPreventive() ? "Preventive" : "Corrective"),
                        Lang.t(priorityLabel(request.getPriority())), Lang.t(statusLabel(request.getStatus())),
                        request.getRequester().getFullName(), request.getCreatedAtText(), request.getSlaDueAtText(),
                        done == null ? "" : done.getTechnician().getFullName(),
                        done == null ? "" : Dates.format(done.getStartDate()),
                        done == null ? "" : Dates.format(done.getCompletionDate()),
                        done == null || done.getWorkPerformed() == null ? ""
                                : Lang.current().written(done.getWorkPerformed()).replaceAll("\\s*\\R\\s*", "; "));
            }
            if (page.size() < EXPORT_BATCH_SIZE) {
                break;
            }
        }
        output.flush();
    }

    public void writePdf(OutputStream output, ReportFilter filter) throws IOException {
        ReportData summary = report(filter, 1);
        ReportExportMetadata metadata = exportMetadata(filter);
        try (PDDocument document = new PDDocument()) {
            ReportPdfExporter pages = new ReportPdfExporter(document);
            pages.writeOverview(metadata, filter, summary);
            pages.beginTable("Machines", new String[]{"Machine", "Location", "Breakdowns", "Downtime (hours)"},
                    new float[]{269, 240, 120, 140}, new boolean[]{false, false, true, true});
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                int pageOffset = offset;
                List<ReportRepository.EquipmentAggregate> equipmentPage = Db.read(
                        () -> repository.equipmentBreakdown(filter, pageOffset, EXPORT_BATCH_SIZE));
                for (ReportRepository.EquipmentAggregate row : equipmentPage) {
                    pages.addTableRow(row.getName(), row.getLocation(), Long.toString(row.getFailures()),
                            decimal(row.getDowntimeHours()));
                }
                if (equipmentPage.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            pages.finishTable();

            pages.beginTable("Technicians", new String[]{"Technician", "Planned hours",
                            "Utilization (%)", "Period before (%)"},
                    new float[]{269, 160, 170, 170}, new boolean[]{false, true, true, true});
            for (TechnicianUtilization metric : summary.getTechnicianMetrics()) {
                pages.addTableRow(metric.getTechnician().getFullName(), decimal(metric.getScheduledHours()),
                        decimal(metric.getUtilizationPercent()), decimal(metric.getPreviousUtilizationPercent()));
            }
            pages.finishTable();

            pages.beginTable("Requests (" + summary.getTotalRequests() + ")",
                    new String[]{"ID", "Title", "Machine", "Location", "Priority", "Status",
                            "Requested by", "Created", "Type", "Deadline"},
                    new float[]{34, 141, 104, 76, 68, 80, 82, 62, 64, 58},
                    new boolean[]{true, false, false, false, false, false, false, false, false, false});
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                List<MaintenanceRequest> page = requestPage(filter, offset, EXPORT_BATCH_SIZE);
                for (MaintenanceRequest request : page) {
                    pages.addTableRow(Long.toString(request.getId()), Lang.current().written(request.getTitle()),
                            request.getEquipment().getName(), request.getEquipment().getLocation(),
                            priorityLabel(request.getPriority()), statusLabel(request.getStatus()),
                            request.getRequester().getFullName(), day(request.getCreatedAt()),
                            request.isPreventive() ? "Preventive" : "Corrective", day(request.getSlaDueAt()));
                }
                if (page.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            pages.finishTable();
            pages.finish();
            document.save(output);
        }
    }

    public void writeXlsx(OutputStream output, ReportFilter filter) throws IOException {
        ReportData summary = report(filter, 1);
        ReportExportMetadata metadata = exportMetadata(filter);
        try (ReportXlsxExporter workbook = new ReportXlsxExporter(metadata, filter, summary)) {
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                int pageOffset = offset;
                List<ReportRepository.EquipmentAggregate> equipmentPage = Db.read(
                        () -> repository.equipmentBreakdown(filter, pageOffset, EXPORT_BATCH_SIZE));
                workbook.addEquipmentRows(equipmentPage);
                if (equipmentPage.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            workbook.addTechnicianRows(summary.getTechnicianMetrics());
            for (int offset = 0; ; offset += EXPORT_BATCH_SIZE) {
                int pageOffset = offset;
                List<MaintenanceRequest> page = requestPage(filter, pageOffset, EXPORT_BATCH_SIZE);
                workbook.addRequestRows(page, latestWork(page));
                if (page.size() < EXPORT_BATCH_SIZE) {
                    break;
                }
            }
            workbook.write(output);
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

    /** The last intervention of each request: a request that was replanned keeps only its final work. */
    private Map<Long, Intervention> latestWork(List<MaintenanceRequest> page) {
        Map<Long, Intervention> latest = new HashMap<>();
        Db.read(() -> repository.findWork(page.stream().map(MaintenanceRequest::getId).toList()))
                .forEach(i -> latest.put(i.getMaintenanceRequest().getId(), i));
        return latest;
    }

    private static String day(LocalDateTime value) {
        return value == null ? "" : value.toLocalDate().toString();
    }

    private ReportExportMetadata exportMetadata(ReportFilter filter) {
        String organization = settings.current().get("organizationName");
        String equipmentName = filter.equipmentId() == null ? Lang.t("All") : Db.read(() -> {
            Equipment selected = equipment.findById(filter.equipmentId());
            if (selected == null) {
                throw new IllegalArgumentException("Selected equipment was not found");
            }
            return selected.getName();
        });
        String technicianName = filter.technicianId() == null ? Lang.t("All") : Db.read(() -> {
            User selected = users.findById(filter.technicianId());
            if (selected == null) {
                throw new IllegalArgumentException("Selected technician was not found");
            }
            return selected.getFullName();
        });
        String location = filter.location() == null ? Lang.t("All") : filter.location();
        String priority = Lang.t(filter.priority() == null ? "All" : priorityLabel(filter.priority()));
        return new ReportExportMetadata(organization, LocalDateTime.now(), equipmentName,
                location, technicianName, priority);
    }

    private static String decimal(Double value) {
        return value == null || !Double.isFinite(value) ? "No data" : ReportFindings.number(value);
    }

    private static String priorityLabel(enums.Priority priority) {
        return priority == null ? "No data" : titleCase(priority.name());
    }

    private static String statusLabel(enums.RequestStatus status) {
        return status == null ? "No data" : titleCase(status.name());
    }

    private static String titleCase(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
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

}
