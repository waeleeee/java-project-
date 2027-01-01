package service;

import entity.MaintenanceRequest;
import enums.Priority;
import enums.RequestStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import repository.ReportRepository;

final class ReportXlsxExporter implements AutoCloseable {
    private static final String NO_DATA = "No data";
    private static final int SUMMARY_HEADER_ROW = 8;
    private final SXSSFWorkbook workbook = new SXSSFWorkbook(100);
    private final SXSSFSheet summarySheet;
    private final SXSSFSheet equipmentSheet;
    private final SXSSFSheet technicianSheet;
    private final SXSSFSheet requestSheet;
    private final ReportExportMetadata metadata;
    private final ReportFilter filter;
    private final ReportService.ReportData report;
    private final CellStyle titleStyle;
    private final CellStyle headerStyle;
    private final CellStyle textStyle;
    private final CellStyle numberStyle;
    private final CellStyle integerStyle;
    private final CellStyle percentStyle;
    private final CellStyle dateStyle;
    private final CellStyle dateTimeStyle;
    private final CellStyle summaryValueStyle;

    ReportXlsxExporter(ReportExportMetadata metadata, ReportFilter filter, ReportService.ReportData report) {
        this.metadata = metadata;
        this.filter = filter;
        this.report = report;
        summarySheet = workbook.createSheet("Summary");
        equipmentSheet = workbook.createSheet("Equipment");
        technicianSheet = workbook.createSheet("Technicians");
        requestSheet = workbook.createSheet("Requests");

        Font titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 16);
        titleFont.setColor(IndexedColors.DARK_BLUE.getIndex());
        titleStyle = style(titleFont, IndexedColors.WHITE.getIndex(), false, HorizontalAlignment.LEFT);

        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setColor(IndexedColors.WHITE.getIndex());
        headerStyle = style(headerFont, IndexedColors.DARK_BLUE.getIndex(), true, HorizontalAlignment.LEFT);

        Font bodyFont = workbook.createFont();
        textStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.LEFT);
        numberStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.RIGHT);
        integerStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.RIGHT);
        percentStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.RIGHT);
        summaryValueStyle = style(bodyFont, IndexedColors.LIGHT_BLUE.getIndex(), true, HorizontalAlignment.LEFT);

        DataFormat formats = workbook.createDataFormat();
        numberStyle.setDataFormat(formats.getFormat("#,##0.00"));
        integerStyle.setDataFormat(formats.getFormat("#,##0"));
        percentStyle.setDataFormat(formats.getFormat("0.00\"%\""));
        summaryValueStyle.setDataFormat(formats.getFormat("#,##0.00"));

        dateStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.LEFT);
        dateStyle.setDataFormat(formats.getFormat("yyyy-mm-dd"));
        dateTimeStyle = style(bodyFont, IndexedColors.WHITE.getIndex(), true, HorizontalAlignment.LEFT);
        dateTimeStyle.setDataFormat(formats.getFormat("yyyy-mm-dd hh:mm"));

        writeSummary();
        writeTableHeader(equipmentSheet, new String[]{"Equipment", "Location", "Failures", "Downtime (hours)"},
                new int[]{34, 28, 15, 22});
        writeTableHeader(technicianSheet,
                new String[]{"Technician", "Scheduled hours", "Utilization (%)", "Previous utilization (%)"},
                new int[]{32, 20, 20, 27});
        writeTableHeader(requestSheet,
                new String[]{"Request ID", "Title", "Equipment", "Location", "Priority", "Status",
                        "Requester", "Created", "Type", "SLA due"},
                new int[]{14, 44, 30, 27, 15, 20, 30, 23, 16, 23});
        if (containsArabic(metadata.organizationName())) {
            for (SXSSFSheet sheet : List.of(summarySheet, equipmentSheet, technicianSheet, requestSheet)) {
                sheet.setRightToLeft(true);
            }
        }
    }

    void addEquipmentRows(List<ReportRepository.EquipmentAggregate> rows) {
        for (ReportRepository.EquipmentAggregate row : rows) {
            Row excelRow = equipmentSheet.createRow(equipmentSheet.getLastRowNum() + 1);
            stringCell(excelRow, 0, row.getName(), textStyle);
            stringCell(excelRow, 1, row.getLocation(), textStyle);
            numberCell(excelRow, 2, row.getFailures(), integerStyle);
            numberCell(excelRow, 3, row.getDowntimeHours(), numberStyle);
            maybeSetRtl(equipmentSheet, row.getName(), row.getLocation());
        }
    }

    void addTechnicianRows(List<ReportService.TechnicianUtilization> rows) {
        for (ReportService.TechnicianUtilization row : rows) {
            Row excelRow = technicianSheet.createRow(technicianSheet.getLastRowNum() + 1);
            stringCell(excelRow, 0, row.getTechnician().getFullName(), textStyle);
            numberCell(excelRow, 1, row.getScheduledHours(), numberStyle);
            numberCell(excelRow, 2, row.getUtilizationPercent(), percentStyle);
            numberCell(excelRow, 3, row.getPreviousUtilizationPercent(), percentStyle);
            maybeSetRtl(technicianSheet, row.getTechnician().getFullName());
        }
    }

    void addRequestRows(List<MaintenanceRequest> rows) {
        for (MaintenanceRequest request : rows) {
            Row excelRow = requestSheet.createRow(requestSheet.getLastRowNum() + 1);
            numberCell(excelRow, 0, request.getId(), integerStyle);
            stringCell(excelRow, 1, request.getTitle(), textStyle);
            stringCell(excelRow, 2, request.getEquipment().getName(), textStyle);
            stringCell(excelRow, 3, request.getEquipment().getLocation(), textStyle);
            stringCell(excelRow, 4, priorityLabel(request.getPriority()), textStyle);
            stringCell(excelRow, 5, statusLabel(request.getStatus()), textStyle);
            stringCell(excelRow, 6, request.getRequester().getFullName(), textStyle);
            dateTimeCell(excelRow, 7, request.getCreatedAt(), dateTimeStyle);
            stringCell(excelRow, 8, request.isPreventive() ? "Preventive" : "Corrective", textStyle);
            dateTimeCell(excelRow, 9, request.getSlaDueAt(), dateTimeStyle);
            maybeSetRtl(requestSheet, request.getTitle(), request.getEquipment().getName(),
                    request.getEquipment().getLocation(), request.getRequester().getFullName());
        }
    }

    void write(OutputStream output) throws IOException {
        addAutoFilter(equipmentSheet, 4);
        addAutoFilter(technicianSheet, 4);
        addAutoFilter(requestSheet, 10);
        workbook.write(output);
        output.flush();
    }

    @Override
    public void close() throws IOException {
        try {
            workbook.close();
        } finally {
            workbook.dispose();
        }
    }

    private void writeSummary() {
        Row title = summarySheet.createRow(0);
        stringCell(title, 0, metadata.organizationName(), titleStyle);
        summarySheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 4));
        summarySheet.setColumnWidth(0, 31 * 256);
        summarySheet.setColumnWidth(1, 21 * 256);
        summarySheet.setColumnWidth(2, 17 * 256);
        summarySheet.setColumnWidth(3, 21 * 256);
        summarySheet.setColumnWidth(4, 31 * 256);

        Row period = summarySheet.createRow(1);
        stringCell(period, 0, "Period from", textStyle);
        dateCell(period, 1, filter.fromDate(), dateStyle);
        stringCell(period, 2, "through", textStyle);
        dateCell(period, 3, filter.toDate(), dateStyle);
        Row generated = summarySheet.createRow(2);
        stringCell(generated, 0, "Generated", textStyle);
        dateTimeCell(generated, 1, metadata.generatedAt(), dateTimeStyle);

        writeFilterRow(3, "Equipment", metadata.equipmentName());
        writeFilterRow(4, "Location", metadata.location());
        writeFilterRow(5, "Technician", metadata.technicianName());
        writeFilterRow(6, "Priority", metadata.priorityName());

        Row header = summarySheet.createRow(SUMMARY_HEADER_ROW);
        String[] headers = {"Metric", "Current value", "Unit", "Previous period", "Trend"};
        for (int i = 0; i < headers.length; i++) {
            stringCell(header, i, headers[i], headerStyle);
        }
        List<MetricRow> metrics = metricRows(report.getMetrics(), report.getPreviousMetrics());
        for (int i = 0; i < metrics.size(); i++) {
            MetricRow metric = metrics.get(i);
            Row row = summarySheet.createRow(SUMMARY_HEADER_ROW + 1 + i);
            stringCell(row, 0, metric.label(), textStyle);
            numberCell(row, 1, metric.current(), metric.valueStyle());
            stringCell(row, 2, metric.unit(), textStyle);
            numberCell(row, 3, metric.previous(), metric.valueStyle());
            stringCell(row, 4, metric.trend(), summaryValueStyle);
        }
        summarySheet.createFreezePane(0, SUMMARY_HEADER_ROW + 1);
        summarySheet.setAutoFilter(new CellRangeAddress(SUMMARY_HEADER_ROW,
                SUMMARY_HEADER_ROW + metrics.size(), 0, headers.length - 1));
    }

    private void writeFilterRow(int rowNumber, String label, String value) {
        Row row = summarySheet.createRow(rowNumber);
        stringCell(row, 0, label, textStyle);
        stringCell(row, 1, value, textStyle);
        if (containsArabic(value)) {
            summarySheet.setRightToLeft(true);
        }
    }

    private List<MetricRow> metricRows(ReportKpis.Metrics current, ReportKpis.Metrics previous) {
        return List.of(
                metric("Backlog", current.getBacklog(), previous.getBacklog(), "requests", integerStyle),
                metric("MTTR", current.getMttrMinutes(), previous.getMttrMinutes(), "minutes", numberStyle),
                metric("Response time", current.getResponseMinutes(), previous.getResponseMinutes(),
                        "minutes", numberStyle),
                metric("SLA compliance", current.getSlaCompliancePercent(), previous.getSlaCompliancePercent(),
                        "%", percentStyle),
                metric("Preventive requests", current.getPreventiveRatioPercent(),
                        previous.getPreventiveRatioPercent(), "%", percentStyle),
                metric("Corrective failures", current.getFailures(), previous.getFailures(), "requests", integerStyle),
                metric("Downtime", current.getDowntimeHours(), previous.getDowntimeHours(), "hours", numberStyle),
                metric("Technician utilization", current.getTechnicianUtilizationPercent(),
                        previous.getTechnicianUtilizationPercent(), "%", percentStyle));
    }

    private MetricRow metric(String label, Number current, Number previous, String unit, CellStyle style) {
        return new MetricRow(label, exportValue(current), exportValue(previous), unit, trend(current, previous), style);
    }

    private Object exportValue(Number value) {
        return value == null || (value instanceof Double number && !Double.isFinite(number))
                ? NO_DATA : value;
    }

    private String trend(Number current, Number previous) {
        if (!hasNumber(current) || !hasNumber(previous)) {
            return NO_DATA;
        }
        double now = current.doubleValue();
        double before = previous.doubleValue();
        if (Double.compare(now, before) == 0) {
            return "No change";
        }
        if (before == 0) {
            return "New";
        }
        String direction = now > before ? "Up " : "Down ";
        return direction + String.format(Locale.ROOT, "%.1f%%", Math.abs(now - before) * 100 / Math.abs(before));
    }

    private static boolean hasNumber(Number value) {
        return value != null && (!(value instanceof Double number) || Double.isFinite(number));
    }

    private void writeTableHeader(SXSSFSheet sheet, String[] headers, int[] widths) {
        Row header = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
            stringCell(header, i, headers[i], headerStyle);
        }
        sheet.createFreezePane(0, 1);
        sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, headers.length - 1));
    }

    private void addAutoFilter(SXSSFSheet sheet, int columns) {
        int lastRow = Math.max(0, sheet.getLastRowNum());
        sheet.setAutoFilter(new CellRangeAddress(0, lastRow, 0, columns - 1));
    }

    private CellStyle style(Font font, short fill, boolean wrap, HorizontalAlignment alignment) {
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(fill);
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(alignment);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(wrap);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBottomBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setTopBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setLeftBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setRightBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
        return style;
    }

    private void stringCell(Row row, int index, String value, CellStyle style) {
        Cell cell = row.createCell(index);
        cell.setCellValue(value == null || value.isBlank() ? NO_DATA : value);
        cell.setCellStyle(style);
    }

    private void numberCell(Row row, int index, Number value, CellStyle style) {
        Cell cell = row.createCell(index);
        if (value == null || (value instanceof Double number && !Double.isFinite(number))) {
            cell.setCellValue(NO_DATA);
        } else {
            cell.setCellValue(value.doubleValue());
            cell.setCellStyle(style);
        }
    }

    private void numberCell(Row row, int index, Object value, CellStyle style) {
        if (value instanceof Number number) {
            numberCell(row, index, number, style);
        } else {
            stringCell(row, index, value == null ? NO_DATA : value.toString(), style);
        }
    }

    private void dateCell(Row row, int index, java.time.LocalDate value, CellStyle style) {
        Cell cell = row.createCell(index);
        if (value == null) {
            cell.setCellValue(NO_DATA);
        } else {
            cell.setCellValue(Date.from(value.atStartOfDay(ZoneId.systemDefault()).toInstant()));
            cell.setCellStyle(style);
        }
    }

    private void dateTimeCell(Row row, int index, LocalDateTime value, CellStyle style) {
        Cell cell = row.createCell(index);
        if (value == null) {
            cell.setCellValue(NO_DATA);
        } else {
            cell.setCellValue(Date.from(value.atZone(ZoneId.systemDefault()).toInstant()));
            cell.setCellStyle(style);
        }
    }

    private void maybeSetRtl(SXSSFSheet sheet, String... values) {
        for (String value : values) {
            if (containsArabic(value)) {
                sheet.setRightToLeft(true);
                return;
            }
        }
    }

    private static boolean containsArabic(String value) {
        return value != null && value.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.ARABIC);
    }

    private static String priorityLabel(Priority priority) {
        return priority == null ? NO_DATA : titleCase(priority.name());
    }

    private static String statusLabel(RequestStatus status) {
        return status == null ? NO_DATA : titleCase(status.name());
    }

    private static String titleCase(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private record MetricRow(String label, Object current, Object previous, String unit,
                             String trend, CellStyle valueStyle) {
    }
}
