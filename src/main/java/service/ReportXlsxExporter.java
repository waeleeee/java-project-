package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import enums.Priority;
import enums.RequestStatus;
import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import repository.ReportRepository;
import util.Lang;

final class ReportXlsxExporter implements AutoCloseable {
    private static final String NO_DATA = "No data";
    private static final int SUMMARY_HEADER_ROW = 8;
    private static final Color INK = new Color(0x14181b);
    private static final Color MUTED = new Color(0x5d6870);
    private static final Color LINE = new Color(0xd3d8dc);
    private static final Color PAST = new Color(0xaab2b9);
    private static final Color SIGNAL = new Color(0xff5a1f);
    private static final String DATE = "d MMM yyyy";
    private final SXSSFWorkbook workbook = new SXSSFWorkbook(100);
    private final SXSSFSheet summarySheet;
    private final SXSSFSheet equipmentSheet;
    private final SXSSFSheet technicianSheet;
    private final SXSSFSheet requestSheet;
    private final ReportExportMetadata metadata;
    private final ReportFilter filter;
    private final ReportService.ReportData report;
    private final XSSFCellStyle titleStyle;
    private final XSSFCellStyle bandStyle;
    private final XSSFCellStyle sectionStyle;
    private final XSSFCellStyle labelStyle;
    private final XSSFCellStyle headerStyle;
    private final XSSFCellStyle textStyle;
    private final XSSFCellStyle strongStyle;
    private final XSSFCellStyle goodStyle;
    private final XSSFCellStyle badStyle;
    private final XSSFCellStyle numberStyle;
    private final XSSFCellStyle integerStyle;
    private final XSSFCellStyle percentStyle;
    private final XSSFCellStyle dateStyle;
    private final XSSFCellStyle dateTimeStyle;

    ReportXlsxExporter(ReportExportMetadata metadata, ReportFilter filter, ReportService.ReportData report) {
        this.metadata = metadata;
        this.filter = filter;
        this.report = report;
        summarySheet = workbook.createSheet(Lang.t("Summary"));
        equipmentSheet = workbook.createSheet(Lang.t("Equipment"));
        technicianSheet = workbook.createSheet(Lang.t("Technicians"));
        requestSheet = workbook.createSheet(Lang.t("Requests"));

        titleStyle = style(font(20, true, Color.WHITE), INK, null);
        bandStyle = style(font(11, false, PAST), INK, null);
        sectionStyle = style(font(13, true, INK), null, null);
        labelStyle = style(font(11, false, MUTED), null, null);
        headerStyle = style(font(11, true, Color.WHITE), INK, null);
        textStyle = style(font(11, false, INK), null, LINE);
        strongStyle = style(font(11, true, INK), null, LINE);
        goodStyle = style(font(11, true, new Color(0x1f7a4d)), null, LINE);
        badStyle = style(font(11, true, new Color(0xb3232a)), null, LINE);
        numberStyle = number("#,##0.0");
        integerStyle = number("#,##0");
        percentStyle = number("0.0%");
        dateStyle = style(font(11, false, INK), null, null);
        dateStyle.setDataFormat(workbook.createDataFormat().getFormat("d mmm yyyy"));
        dateTimeStyle = style(font(11, false, INK), null, LINE);
        dateTimeStyle.setDataFormat(workbook.createDataFormat().getFormat("d mmm yyyy, hh:mm"));

        writeSummary();
        writeTableHeader(equipmentSheet, new String[]{"Machine", "Location", "Breakdowns", "Downtime (hours)"},
                new int[]{36, 28, 20, 20});
        writeTableHeader(technicianSheet,
                new String[]{"Technician", "Planned hours", "Utilization", "Period before"},
                new int[]{32, 18, 22, 18});
        writeTableHeader(requestSheet,
                new String[]{"ID", "Title", "Machine", "Location", "Priority", "Status", "Requested by", "Created",
                        "Type", "Deadline", "Technician", "Finished", "Work done"},
                new int[]{9, 42, 26, 20, 12, 14, 24, 21, 14, 21, 24, 21, 60});
        if (containsArabic(metadata.organizationName())) {
            for (SXSSFSheet sheet : List.of(summarySheet, equipmentSheet, technicianSheet, requestSheet)) {
                sheet.setRightToLeft(true);
            }
        }
    }

    void addEquipmentRows(List<ReportRepository.EquipmentAggregate> rows) {
        for (ReportRepository.EquipmentAggregate row : rows) {
            Row excelRow = equipmentSheet.createRow(equipmentSheet.getLastRowNum() + 1);
            stringCell(excelRow, 0, row.getName(), strongStyle);
            stringCell(excelRow, 1, row.getLocation(), textStyle);
            numberCell(excelRow, 2, row.getFailures(), integerStyle);
            numberCell(excelRow, 3, row.getDowntimeHours(), numberStyle);
            maybeSetRtl(equipmentSheet, row.getName(), row.getLocation());
        }
    }

    void addTechnicianRows(List<ReportService.TechnicianUtilization> rows) {
        for (ReportService.TechnicianUtilization row : rows) {
            Row excelRow = technicianSheet.createRow(technicianSheet.getLastRowNum() + 1);
            stringCell(excelRow, 0, row.getTechnician().getFullName(), strongStyle);
            numberCell(excelRow, 1, row.getScheduledHours(), numberStyle);
            numberCell(excelRow, 2, row.getUtilizationPercent(), percentStyle);
            numberCell(excelRow, 3, row.getPreviousUtilizationPercent(), percentStyle);
            maybeSetRtl(technicianSheet, row.getTechnician().getFullName());
        }
    }

    /** @param work latest intervention of each request, by request id */
    void addRequestRows(List<MaintenanceRequest> rows, Map<Long, Intervention> work) {
        for (MaintenanceRequest request : rows) {
            Row excelRow = requestSheet.createRow(requestSheet.getLastRowNum() + 1);
            numberCell(excelRow, 0, request.getId(), integerStyle);
            stringCell(excelRow, 1, Lang.current().written(request.getTitle()), strongStyle);
            stringCell(excelRow, 2, request.getEquipment().getName(), textStyle);
            stringCell(excelRow, 3, request.getEquipment().getLocation(), textStyle);
            stringCell(excelRow, 4, priorityLabel(request.getPriority()), textStyle);
            stringCell(excelRow, 5, statusLabel(request.getStatus()), textStyle);
            stringCell(excelRow, 6, request.getRequester().getFullName(), textStyle);
            dateTimeCell(excelRow, 7, request.getCreatedAt(), dateTimeStyle);
            stringCell(excelRow, 8, Lang.t(request.isPreventive() ? "Preventive" : "Corrective"), textStyle);
            dateTimeCell(excelRow, 9, request.getSlaDueAt(), dateTimeStyle);
            Intervention done = work.get(request.getId());
            stringCell(excelRow, 10, done == null ? Lang.t("Not assigned") : done.getTechnician().getFullName(), textStyle);
            if (done == null || done.getCompletionDate() == null) {
                stringCell(excelRow, 11, Lang.t("Not finished"), textStyle);
            } else {
                dateTimeCell(excelRow, 11, done.getCompletionDate(), dateTimeStyle);
            }
            stringCell(excelRow, 12, done == null || done.getWorkPerformed() == null ? "-"
                    : Lang.current().written(done.getWorkPerformed()),
                    textStyle);
            maybeSetRtl(requestSheet, request.getTitle(), request.getEquipment().getName(),
                    request.getEquipment().getLocation(), request.getRequester().getFullName());
        }
    }

    void write(OutputStream output) throws IOException {
        addAutoFilter(equipmentSheet, 4);
        addAutoFilter(technicianSheet, 4);
        addAutoFilter(requestSheet, 13);
        dataBar(equipmentSheet, 2);
        dataBar(technicianSheet, 2);
        for (SXSSFSheet sheet : List.of(summarySheet, equipmentSheet, technicianSheet, requestSheet)) {
            sheet.setFitToPage(true);
            sheet.getPrintSetup().setLandscape(true);
            sheet.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
            sheet.getPrintSetup().setFitHeight((short) 0);
            sheet.getFooter().setRight(Lang.t("Page {0} of {1}", "&P", "&N"));
        }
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
        summarySheet.setDisplayGridlines(false);
        int[] widths = {34, 20, 14, 20, 28};
        for (int i = 0; i < widths.length; i++) {
            summarySheet.setColumnWidth(i, widths[i] * 256);
        }
        band(0, metadata.organizationName() + "  |  " + Lang.t("Maintenance report"), titleStyle, 42);
        Lang lang = Lang.current();
        band(1, Lang.t("{0} to {1}", lang.date(filter.fromDate(), DATE), lang.date(filter.toDate(), DATE)) + "  |  "
                + Lang.t("Created {0}", lang.date(metadata.generatedAt(), DATE)), bandStyle, 24);
        summarySheet.createRow(2).setHeightInPoints(10);
        writeFilterRow(3, "Machine", metadata.equipmentName());
        writeFilterRow(4, "Location", metadata.location());
        writeFilterRow(5, "Technician", metadata.technicianName());
        writeFilterRow(6, "Priority", metadata.priorityName());

        Row header = summarySheet.createRow(SUMMARY_HEADER_ROW);
        header.setHeightInPoints(24);
        String[] headers = {"Figure", "This period", "Unit", "Period before", "Change"};
        for (int i = 0; i < headers.length; i++) {
            stringCell(header, i, Lang.t(headers[i]), headerStyle);
        }
        List<MetricRow> metrics = metricRows(report.getMetrics(), report.getPreviousMetrics());
        for (int i = 0; i < metrics.size(); i++) {
            MetricRow metric = metrics.get(i);
            Row row = summarySheet.createRow(SUMMARY_HEADER_ROW + 1 + i);
            row.setHeightInPoints(21);
            stringCell(row, 0, Lang.t(metric.label()), strongStyle);
            numberCell(row, 1, metric.current(), metric.style());
            stringCell(row, 2, Lang.t(metric.unit()).strip(), textStyle);
            numberCell(row, 3, metric.previous(), metric.style());
            stringCell(row, 4, trend(metric.current(), metric.previous()), changeStyle(metric));
        }

        int next = SUMMARY_HEADER_ROW + metrics.size() + 2;
        stringCell(summarySheet.createRow(next), 0, Lang.t("What stands out"), sectionStyle);
        for (String finding : ReportFindings.of(report.getMetrics(), report.getPreviousMetrics(),
                report.getEquipmentMetrics())) {
            stringCell(summarySheet.createRow(++next), 0, finding, dateStyle);
            summarySheet.addMergedRegion(new CellRangeAddress(next, next, 0, widths.length - 1));
        }
    }

    private void band(int rowNumber, String text, XSSFCellStyle style, int height) {
        Row row = summarySheet.createRow(rowNumber);
        row.setHeightInPoints(height);
        for (int i = 0; i < 5; i++) {
            row.createCell(i).setCellStyle(style);
        }
        row.getCell(0).setCellValue("  " + text);
        summarySheet.addMergedRegion(new CellRangeAddress(rowNumber, rowNumber, 0, 4));
    }

    private void writeFilterRow(int rowNumber, String label, String value) {
        Row row = summarySheet.createRow(rowNumber);
        stringCell(row, 0, Lang.t(label), labelStyle);
        stringCell(row, 1, value, dateStyle);
        if (containsArabic(value)) {
            summarySheet.setRightToLeft(true);
        }
    }

    private List<MetricRow> metricRows(ReportKpis.Metrics now, ReportKpis.Metrics before) {
        return List.of(
                new MetricRow("Open requests", now.getBacklog(), before.getBacklog(), "requests", -1, integerStyle),
                new MetricRow("Average repair time", hours(now.getMttrMinutes()), hours(before.getMttrMinutes()),
                        "hours", -1, numberStyle),
                new MetricRow("Average response time", hours(now.getResponseMinutes()),
                        hours(before.getResponseMinutes()), "hours", -1, numberStyle),
                new MetricRow("Deadlines met", now.getSlaCompliancePercent(), before.getSlaCompliancePercent(),
                        "%", 1, percentStyle),
                new MetricRow("Breakdowns", now.getFailures(), before.getFailures(), "requests", -1, integerStyle),
                new MetricRow("Downtime", now.getDowntimeHours(), before.getDowntimeHours(), "hours", -1, numberStyle),
                new MetricRow("Preventive share", now.getPreventiveRatioPercent(), before.getPreventiveRatioPercent(),
                        "%", 1, percentStyle),
                new MetricRow("Technician utilization", now.getTechnicianUtilizationPercent(),
                        before.getTechnicianUtilizationPercent(), "%", 0, percentStyle));
    }

    private static Double hours(Double minutes) {
        return ReportFindings.known(minutes) ? (Double) (minutes / 60) : null;
    }

    private XSSFCellStyle changeStyle(MetricRow metric) {
        if (metric.better() == 0 || !hasNumber(metric.current()) || !hasNumber(metric.previous())) {
            return textStyle;
        }
        int direction = Double.compare(metric.current().doubleValue(), metric.previous().doubleValue());
        return direction == 0 ? textStyle : direction == metric.better() ? goodStyle : badStyle;
    }

    private String trend(Number current, Number previous) {
        if (!hasNumber(current) || !hasNumber(previous)) {
            return Lang.t(NO_DATA);
        }
        double now = current.doubleValue();
        double before = previous.doubleValue();
        if (Double.compare(now, before) == 0) {
            return Lang.t("No change");
        }
        if (before == 0) {
            return Lang.t("New value");
        }
        double change = Math.abs(now - before) * 100 / Math.abs(before);
        return Lang.t(now > before ? "Up" : "Down") + " " + String.format(Lang.current().getLocale(), "%.1f", change)
                + Lang.t("%");
    }

    private static boolean hasNumber(Number value) {
        return value != null && (!(value instanceof Double number) || Double.isFinite(number));
    }

    private void writeTableHeader(SXSSFSheet sheet, String[] headers, int[] widths) {
        Row header = sheet.createRow(0);
        header.setHeightInPoints(26);
        sheet.setRepeatingRows(new CellRangeAddress(0, 0, -1, -1));
        for (int i = 0; i < headers.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
            stringCell(header, i, Lang.t(headers[i]), headerStyle);
        }
        sheet.createFreezePane(0, 1);
        sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, headers.length - 1));
    }

    private void addAutoFilter(SXSSFSheet sheet, int columns) {
        int lastRow = Math.max(0, sheet.getLastRowNum());
        sheet.setAutoFilter(new CellRangeAddress(0, lastRow, 0, columns - 1));
    }

    private void dataBar(SXSSFSheet sheet, int column) {
        if (sheet.getLastRowNum() < 1) {
            return;
        }
        var formatting = sheet.getSheetConditionalFormatting();
        formatting.addConditionalFormatting(
                new CellRangeAddress[]{new CellRangeAddress(1, sheet.getLastRowNum(), column, column)},
                formatting.createConditionalFormattingRule(new XSSFColor(new byte[]{
                        (byte) SIGNAL.getRed(), (byte) SIGNAL.getGreen(), (byte) SIGNAL.getBlue()}, null)));
    }

    private Font font(int size, boolean bold, Color color) {
        XSSFFont font = (XSSFFont) workbook.createFont();
        font.setFontHeightInPoints((short) size);
        font.setBold(bold);
        font.setColor(new XSSFColor(color, null));
        return font;
    }

    private XSSFCellStyle number(String format) {
        XSSFCellStyle style = style(font(11, false, INK), null, LINE);
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setDataFormat(workbook.createDataFormat().getFormat(format));
        return style;
    }

    private XSSFCellStyle style(Font font, Color fill, Color line) {
        XSSFCellStyle style = (XSSFCellStyle) workbook.createCellStyle();
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        if (fill != null) {
            style.setFillForegroundColor(new XSSFColor(fill, null));
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        if (line != null) {
            style.setWrapText(true);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBottomBorderColor(new XSSFColor(line, null));
        }
        return style;
    }

    private void stringCell(Row row, int index, String value, CellStyle style) {
        Cell cell = row.createCell(index);
        cell.setCellValue(value == null || value.isBlank() ? Lang.t(NO_DATA) : value);
        cell.setCellStyle(style);
    }

    private void numberCell(Row row, int index, Number value, CellStyle style) {
        Cell cell = row.createCell(index);
        if (value == null || (value instanceof Double number && !Double.isFinite(number))) {
            cell.setCellValue(Lang.t(NO_DATA));
            cell.setCellStyle(textStyle);
        } else {
            cell.setCellValue(style == percentStyle ? value.doubleValue() / 100 : value.doubleValue());
            cell.setCellStyle(style);
        }
    }

    private void dateTimeCell(Row row, int index, LocalDateTime value, CellStyle style) {
        Cell cell = row.createCell(index);
        if (value == null) {
            cell.setCellValue(Lang.t(NO_DATA));
            cell.setCellStyle(textStyle);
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
        return Lang.t(priority == null ? NO_DATA : titleCase(priority.name()));
    }

    private static String statusLabel(RequestStatus status) {
        return Lang.t(status == null ? NO_DATA : titleCase(status.name()));
    }

    private static String titleCase(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** @param better 1 when a higher figure is better, -1 when a lower one is, 0 when neither */
    private record MetricRow(String label, Number current, Number previous, String unit, int better,
                             CellStyle style) {
    }
}
