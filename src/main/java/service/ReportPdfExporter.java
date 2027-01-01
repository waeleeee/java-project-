package service;

import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.ArabicShapingException;
import com.ibm.icu.text.Bidi;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import repository.ReportRepository;
import util.Lang;

final class ReportPdfExporter {
    private static final float PAGE_WIDTH = PDRectangle.A4.getHeight();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getWidth();
    private static final PDRectangle LANDSCAPE_A4 = new PDRectangle(PAGE_WIDTH, PAGE_HEIGHT);
    private static final float MARGIN = 36;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;
    private static final float BOTTOM = 44;
    private static final Color INK = new Color(0x14181b);
    private static final Color TEXT = new Color(0x2f383f);
    private static final Color MUTED = new Color(0x5d6870);
    private static final Color LINE = new Color(0xd3d8dc);
    private static final Color SOFT = new Color(0xf1f3f4);
    private static final Color PAST = new Color(0xaab2b9);
    private static final Color SIGNAL = new Color(0xff5a1f);
    private static final Color GOOD = new Color(0x1f7a4d);
    private static final Color BAD = new Color(0xb3232a);
    private static final String DATE_TIME = "d MMM yyyy, HH:mm";
    private static final String DATE = "d MMM yyyy";
    private static final String NO_DATA = "No data";
    /** Columns filled with words of the application, not with names. */
    private static final List<String> TRANSLATED = List.of("Priority", "Status", "Type");
    private static final List<String> PRIORITIES = List.of("low", "medium", "high", "critical");
    private static final float BODY_SIZE = 8.5f;
    private static final float BODY_LEADING = 11;

    private final PDDocument document;
    private final PDType0Font font;
    private PDPageContentStream content;
    private float y;
    private String runningTitle;
    private String tableTitle;
    private String[] tableHeaders;
    private float[] columnWidths;
    private boolean[] rightAligned;
    private boolean tableHasRows;

    ReportPdfExporter(PDDocument document) throws IOException {
        this.document = document;
        try (InputStream input = ReportPdfExporter.class.getResourceAsStream(
                "/reporting/fonts/NotoSansArabic-VF.ttf")) {
            if (input == null) {
                throw new IOException("Bundled Noto Sans Arabic font is missing");
            }
            font = PDType0Font.load(document, input, true);
        }
    }

    void writeOverview(ReportExportMetadata metadata, ReportFilter filter, ReportService.ReportData report)
            throws IOException {
        Lang lang = Lang.current();
        String period = Lang.t("{0} to {1}", lang.date(filter.fromDate(), DATE), lang.date(filter.toDate(), DATE));
        runningTitle = metadata.organizationName() + "    " + period;
        closePage();
        PDPage page = new PDPage(LANDSCAPE_A4);
        document.addPage(page);
        content = new PDPageContentStream(document, page);

        fill(INK, 0, PAGE_HEIGHT - 104, PAGE_WIDTH, 104);
        drawMark(MARGIN, PAGE_HEIGHT - 78, 48, Color.WHITE, INK);
        bold(Lang.t("Maintenance report"), MARGIN + 66, PAGE_HEIGHT - 52, 25, Color.WHITE, Alignment.LEFT, 380);
        drawText(ellipsize(metadata.organizationName(), 380, 11), MARGIN + 66, PAGE_HEIGHT - 72, 11, PAST,
                Alignment.LEFT, 380);
        bold(period, PAGE_WIDTH - MARGIN - 300, PAGE_HEIGHT - 50, 13, Color.WHITE, Alignment.RIGHT, 300);
        drawText(Lang.t("Created {0}", lang.date(metadata.generatedAt(), DATE_TIME)), PAGE_WIDTH - MARGIN - 300,
                PAGE_HEIGHT - 72, 9, PAST, Alignment.RIGHT, 300);

        y = PAGE_HEIGHT - 124;
        String[][] filters = {{"Machine", metadata.equipmentName()}, {"Location", metadata.location()},
                {"Technician", metadata.technicianName()}, {"Priority", metadata.priorityName()}};
        for (int i = 0; i < filters.length; i++) {
            float x = MARGIN + i * CONTENT_WIDTH / 4;
            drawText(Lang.t("{0}: {1}", Lang.t(filters[i][0]), ellipsize(filters[i][1], 120, 9)), x, y, 9, MUTED, Alignment.LEFT, 180);
        }

        y -= 30;
        bold(Lang.t("What stands out"), MARGIN, y, 13, INK, Alignment.LEFT, CONTENT_WIDTH);
        y -= 18;
        for (String finding : ReportFindings.of(report.getMetrics(), report.getPreviousMetrics(),
                report.getEquipmentMetrics())) {
            fill(SIGNAL, MARGIN, y + 1.5f, 5, 5);
            drawText(ellipsize(finding, CONTENT_WIDTH - 20, 10.5f), MARGIN + 14, y, 10.5f, TEXT, Alignment.LEFT,
                    CONTENT_WIDTH - 20);
            y -= 16;
        }
        y -= 10;
        drawKpis(report.getMetrics(), report.getPreviousMetrics());
        drawCharts(report.getMetrics(), report.getPreviousMetrics(), report.getEquipmentMetrics());
    }

    void beginTable(String title, String[] headers, float[] widths, boolean[] rightColumns) throws IOException {
        if (headers.length != widths.length || headers.length != rightColumns.length) {
            throw new IllegalArgumentException("Table headers, widths, and alignments must have equal lengths");
        }
        float width = 0;
        for (float columnWidth : widths) {
            width += columnWidth;
        }
        if (width > CONTENT_WIDTH + 0.01f) {
            throw new IllegalArgumentException("Report table is wider than the A4 page");
        }
        tableTitle = title;
        tableHeaders = headers.clone();
        columnWidths = widths.clone();
        rightAligned = rightColumns.clone();
        tableHasRows = false;
        if (y < BOTTOM + 150 || document.getNumberOfPages() < 2) {
            newPage();
        } else {
            y -= 34;
        }
        drawTitle(Lang.current().message(title));
        drawTableHeader();
    }

    private static String shown(String header, String value) {
        return NO_DATA.equals(value) || TRANSLATED.contains(header) ? Lang.t(value) : value;
    }

    void addTableRow(String... values) throws IOException {
        if (tableHeaders == null) {
            throw new IllegalStateException("Start a report table before adding rows");
        }
        if (values.length != tableHeaders.length) {
            throw new IllegalArgumentException("Report row does not match the table columns");
        }
        List<List<String>> wrapped = new ArrayList<>(values.length);
        int maxLines = 1;
        for (int i = 0; i < values.length; i++) {
            List<String> lines = wrap(shown(tableHeaders[i], values[i]), columnWidths[i] - 12 - signWidth(tableHeaders[i]), BODY_SIZE);
            wrapped.add(lines);
            maxLines = Math.max(maxLines, lines.size());
        }
        float rowHeight = maxLines * BODY_LEADING + 9;
        if (y - rowHeight < BOTTOM) {
            newPage();
            drawTitle(Lang.t("{0}, continued", Lang.current().message(tableTitle)));
            drawTableHeader();
        }

        float x = MARGIN;
        for (int i = 0; i < values.length; i++) {
            float baseline = y - 13;
            float indent = drawSign(tableHeaders[i], values[i], x, baseline);
            for (String line : wrapped.get(i)) {
                drawText(line, x + indent, baseline, BODY_SIZE, i == keyColumn() ? INK : TEXT,
                        rightAligned[i] ? Alignment.RIGHT : Alignment.AUTO, columnWidths[i] - 12 - indent);
                baseline -= BODY_LEADING;
            }
            x += columnWidths[i];
        }
        rule(LINE, 0.5f, MARGIN, y - rowHeight, x - MARGIN);
        y -= rowHeight;
        tableHasRows = true;
    }

    void finishTable() throws IOException {
        if (tableHeaders == null) {
            return;
        }
        if (!tableHasRows) {
            String[] noData = new String[tableHeaders.length];
            noData[0] = NO_DATA;
            addTableRow(noData);
        }
        tableHeaders = null;
        columnWidths = null;
        rightAligned = null;
    }

    void finish() throws IOException {
        closePage();
        int pageCount = document.getNumberOfPages();
        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            PDPage page = document.getPage(pageIndex);
            try (PDPageContentStream footer = new PDPageContentStream(document, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                drawText(footer, pageIndex == 0 ? Lang.t("Each figure is compared with the period of the same length just before.")
                                : runningTitle,
                        MARGIN, 22, 8, MUTED, Alignment.LEFT, 400);
                drawText(footer, Lang.t("Page {0} of {1}", pageIndex + 1, pageCount),
                        PAGE_WIDTH - MARGIN - 100, 22, 8, MUTED, Alignment.RIGHT, 100);
            }
        }
    }

    private void drawKpis(ReportKpis.Metrics now, ReportKpis.Metrics before) throws IOException {
        List<Kpi> kpis = List.of(
                new Kpi("Open requests", (double) now.getBacklog(), (double) before.getBacklog(), "", -1),
                new Kpi("Average repair time", now.getMttrMinutes(), before.getMttrMinutes(), "min", -1),
                new Kpi("Average response time", now.getResponseMinutes(), before.getResponseMinutes(), "min", -1),
                new Kpi("Deadlines met", now.getSlaCompliancePercent(), before.getSlaCompliancePercent(), "%", 1),
                new Kpi("Breakdowns", (double) now.getFailures(), (double) before.getFailures(), "", -1),
                new Kpi("Downtime", now.getDowntimeHours(), before.getDowntimeHours(), "h", -1),
                new Kpi("Preventive share", now.getPreventiveRatioPercent(), before.getPreventiveRatioPercent(), "%", 1),
                new Kpi("Technician utilization", now.getTechnicianUtilizationPercent(),
                        before.getTechnicianUtilizationPercent(), "%", 0));
        float width = CONTENT_WIDTH / 4;
        float height = 64;
        for (int i = 0; i < kpis.size(); i++) {
            Kpi kpi = kpis.get(i);
            float x = MARGIN + i % 4 * width;
            float top = y - i / 4 * height;
            rule(i < 4 ? INK : LINE, i < 4 ? 1.2f : 0.6f, x, top, width);
            drawText(Lang.t(kpi.label()), x, top - 15, 8.5f, MUTED, Alignment.LEFT, width);
            bold(display(kpi.now(), kpi.unit()), x, top - 37, 19, ReportFindings.known(kpi.now()) ? INK : MUTED,
                    Alignment.LEFT, width);
            drawChange(kpi, x, top - 52, width);
        }
        y -= height * 2 + 12;
    }

    private void drawChange(Kpi kpi, float x, float baseline, float width) throws IOException {
        if (!ReportFindings.known(kpi.before())) {
            drawText(Lang.t("No data for the period before"), x, baseline, 8, MUTED, Alignment.LEFT, width);
            return;
        }
        String before = Lang.t("before: {0}", display(kpi.before(), kpi.unit()));
        int direction = ReportFindings.known(kpi.now()) ? Double.compare(kpi.now(), kpi.before()) : 0;
        if (direction == 0) {
            drawText(ReportFindings.known(kpi.now()) ? Lang.t("Same as before") : before, x, baseline, 8, MUTED, Alignment.LEFT, width);
            return;
        }
        Color color = kpi.better() == 0 ? MUTED : direction == kpi.better() ? GOOD : BAD;
        content.setNonStrokingColor(color);
        content.moveTo(x, baseline + (direction > 0 ? 0 : 5.5f));
        content.lineTo(x + 6, baseline + (direction > 0 ? 0 : 5.5f));
        content.lineTo(x + 3, baseline + (direction > 0 ? 5.5f : 0));
        content.fill();
        drawText(Lang.t(direction > 0 ? "Up" : "Down") + ", " + before, x + 10, baseline, 8, color, Alignment.LEFT, width);
    }

    private void drawCharts(ReportKpis.Metrics now, ReportKpis.Metrics before,
                            List<ReportRepository.EquipmentAggregate> equipment) throws IOException {
        float gap = 36;
        float width = (CONTENT_WIDTH - gap) / 2;
        float top = y;
        rule(INK, 1.2f, MARGIN, top, width);
        bold(Lang.t("Compared with the period before"), MARGIN, top - 18, 11, INK, Alignment.LEFT, width);
        float beforeAt = MARGIN + width - measure(Lang.t("Before"), 8) - 1;
        float nowAt = beforeAt - measure(Lang.t("Now"), 8) - 22;
        fill(INK, nowAt - 10, top - 18, 7, 7);
        drawText(Lang.t("Now"), nowAt, top - 17.5f, 8, MUTED, Alignment.LEFT, 60);
        fill(PAST, beforeAt - 10, top - 18, 7, 7);
        drawText(Lang.t("Before"), beforeAt, top - 17.5f, 8, MUTED, Alignment.LEFT, 60);
        String[] labels = {"Deadlines met", "Preventive share", "Technician utilization"};
        Double[][] values = {{now.getSlaCompliancePercent(), before.getSlaCompliancePercent()},
                {now.getPreventiveRatioPercent(), before.getPreventiveRatioPercent()},
                {now.getTechnicianUtilizationPercent(), before.getTechnicianUtilizationPercent()}};
        for (int i = 0; i < labels.length; i++) {
            float rowTop = top - 36 - i * 30;
            drawText(Lang.t(labels[i]), MARGIN, rowTop - 11, 8.5f, TEXT, Alignment.LEFT, 110);
            drawBar(MARGIN + 112, rowTop - 9, width - 152, values[i][0], INK);
            drawBar(MARGIN + 112, rowTop - 20, width - 152, values[i][1], PAST);
        }

        float x = MARGIN + width + gap;
        rule(INK, 1.2f, x, top, width);
        bold(Lang.t("Breakdowns by machine"), x, top - 18, 11, INK, Alignment.LEFT, width);
        List<ReportRepository.EquipmentAggregate> worst = equipment.stream().filter(e -> e.getFailures() > 0)
                .sorted(ReportFindings.WORST_LAST.reversed())
                .limit(5).toList();
        if (worst.isEmpty()) {
            drawText(Lang.t("No breakdown was reported in this period."), x, top - 44, 9, MUTED, Alignment.LEFT, width);
        }
        for (int i = 0; i < worst.size(); i++) {
            float baseline = top - 42 - i * 18;
            float bar = (width - 176) * worst.get(i).getFailures() / worst.get(0).getFailures();
            drawText(ellipsize(worst.get(i).getName(), 142, 8.5f), x, baseline, 8.5f, TEXT, Alignment.LEFT, 142);
            fill(i == 0 ? SIGNAL : INK, x + 150, baseline - 2, bar, 9);
            drawText(Long.toString(worst.get(i).getFailures()), x + 155 + bar, baseline, 8.5f, INK, Alignment.LEFT, 20);
        }
        y = top - 126;
    }

    private void drawBar(float x, float bottom, float maxWidth, Double value, Color color) throws IOException {
        if (!ReportFindings.known(value)) {
            drawText(Lang.t(NO_DATA), x, bottom + 1.5f, 8, MUTED, Alignment.LEFT, maxWidth);
            return;
        }
        float width = maxWidth * (float) Math.max(0, Math.min(100, value)) / 100f;
        fill(SOFT, x, bottom, maxWidth, 9);
        fill(color, x, bottom, width, 9);
        drawText(ReportFindings.number(value) + Lang.t("%"), x + maxWidth + 5, bottom + 1.5f, 8, MUTED, Alignment.LEFT, 35);
    }

    private void drawTitle(String title) throws IOException {
        bold(title, MARGIN, y, 17, INK, Alignment.LEFT, CONTENT_WIDTH);
        y -= 16;
    }

    private void drawTableHeader() throws IOException {
        float x = MARGIN;
        for (int i = 0; i < tableHeaders.length; i++) {
            bold(Lang.t(tableHeaders[i]), x, y - 12, 8, MUTED, rightAligned[i] ? Alignment.RIGHT : Alignment.LEFT,
                    columnWidths[i] - 12);
            x += columnWidths[i];
        }
        y -= 19;
        rule(INK, 1.2f, MARGIN, y, x - MARGIN);
    }

    /** The column that names the row: the first one that is not a number. */
    private int keyColumn() {
        return rightAligned[0] && rightAligned.length > 1 ? 1 : 0;
    }

    private static float signWidth(String header) {
        return "Priority".equals(header) ? 17 : "Status".equals(header) ? 10 : 0;
    }

    /** Same signs as in the application: signal bars for the priority, a dot for the status. */
    private float drawSign(String header, String value, float x, float baseline) throws IOException {
        int level = value == null ? -1 : PRIORITIES.indexOf(value.toLowerCase(Locale.ROOT));
        if ("Priority".equals(header) && level >= 0) {
            for (int i = 0; i < 4; i++) {
                fill(i > level ? LINE : level == 3 ? BAD : INK, x + i * 3.2f, baseline - 0.5f, 2.2f, 3 + i * 1.7f);
            }
        } else if ("Status".equals(header) && value != null && !value.isBlank()) {
            content.setNonStrokingColor("In progress".equals(value) ? SIGNAL : "Completed".equals(value) ? GOOD
                    : "Rejected".equals(value) ? BAD : PAST);
            circle(x + 2.6f, baseline + 2.8f, 2.6f);
            content.fill();
        }
        return signWidth(header);
    }

    /** The MAINTENIX mark: an M built from two levers around one pivot. */
    private void drawMark(float x, float bottom, float size, Color color, Color ground) throws IOException {
        float unit = size / 32;
        content.setStrokingColor(color);
        content.setLineWidth(5 * unit);
        content.setLineJoinStyle(0);
        content.moveTo(x + 5 * unit, bottom + 5 * unit);
        content.lineTo(x + 5 * unit, bottom + 25.5f * unit);
        content.lineTo(x + 16 * unit, bottom + 14.5f * unit);
        content.lineTo(x + 27 * unit, bottom + 25.5f * unit);
        content.lineTo(x + 27 * unit, bottom + 5 * unit);
        content.stroke();
        content.setNonStrokingColor(SIGNAL);
        content.setStrokingColor(ground);
        content.setLineWidth(1.8f * unit);
        circle(x + 16 * unit, bottom + 14.5f * unit, 4.6f * unit);
        content.fillAndStroke();
    }

    private void circle(float x, float centre, float radius) throws IOException {
        float k = radius * 0.5523f;
        content.moveTo(x - radius, centre);
        content.curveTo(x - radius, centre + k, x - k, centre + radius, x, centre + radius);
        content.curveTo(x + k, centre + radius, x + radius, centre + k, x + radius, centre);
        content.curveTo(x + radius, centre - k, x + k, centre - radius, x, centre - radius);
        content.curveTo(x - k, centre - radius, x - radius, centre - k, x - radius, centre);
        content.closePath();
    }

    private void fill(Color color, float x, float bottom, float width, float height) throws IOException {
        content.setNonStrokingColor(color);
        content.addRect(x, bottom, width, height);
        content.fill();
    }

    private void rule(Color color, float thickness, float x, float at, float width) throws IOException {
        content.setStrokingColor(color);
        content.setLineWidth(thickness);
        content.moveTo(x, at);
        content.lineTo(x + width, at);
        content.stroke();
    }

    private void newPage() throws IOException {
        closePage();
        PDPage page = new PDPage(LANDSCAPE_A4);
        document.addPage(page);
        content = new PDPageContentStream(document, page);
        drawMark(PAGE_WIDTH - MARGIN - 20, PAGE_HEIGHT - 48, 20, INK, Color.WHITE);
        y = PAGE_HEIGHT - 46;
    }

    private void closePage() throws IOException {
        if (content != null) {
            content.close();
            content = null;
        }
    }

    /** The bundled font has one weight, so bold text is drawn with a thin outline of the same colour. */
    private void bold(String value, float x, float baseline, float size, Color color, Alignment alignment,
                      float maxWidth) throws IOException {
        content.setRenderingMode(RenderingMode.FILL_STROKE);
        content.setStrokingColor(color);
        content.setLineWidth(size * 0.032f);
        drawText(value, x, baseline, size, color, alignment, maxWidth);
        content.setRenderingMode(RenderingMode.FILL);
    }

    private void drawText(String value, float x, float baseline, float size, Color color,
                          Alignment alignment, float maxWidth) throws IOException {
        drawText(content, value, x, baseline, size, color, alignment, maxWidth);
    }

    private void drawText(PDPageContentStream stream, String value, float x, float baseline, float size,
                          Color color, Alignment alignment, float maxWidth) throws IOException {
        String display = visualText(value);
        float textWidth = font.getStringWidth(display) / 1000f * size;
        Alignment effective = alignment == Alignment.AUTO
                ? (containsArabic(value) ? Alignment.RIGHT : Alignment.LEFT) : alignment;
        float drawX = switch (effective) {
            case RIGHT -> x + maxWidth - textWidth;
            case CENTER -> x + (maxWidth - textWidth) / 2;
            default -> x;
        };
        stream.beginText();
        stream.setFont(font, size);
        stream.setNonStrokingColor(color);
        stream.newLineAtOffset(drawX, baseline);
        stream.showText(display);
        stream.endText();
    }

    private List<String> wrap(String value, float width, float size) throws IOException {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            return List.of("");
        }
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (measure(candidate, size) <= width) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                List<String> fragments = splitLongWord(word, width, size);
                lines.addAll(fragments.subList(0, fragments.size() - 1));
                current.append(fragments.get(fragments.size() - 1));
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private List<String> splitLongWord(String word, float width, float size) throws IOException {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int offset = 0; offset < word.length();) {
            int codePoint = word.codePointAt(offset);
            String candidate = current.toString() + new String(Character.toChars(codePoint));
            if (!current.isEmpty() && measure(candidate, size) > width) {
                parts.add(current.toString());
                current.setLength(0);
            }
            current.appendCodePoint(codePoint);
            offset += Character.charCount(codePoint);
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private float measure(String value, float size) throws IOException {
        return font.getStringWidth(visualText(value)) / 1000f * size;
    }

    private String visualText(String value) throws IOException {
        String text = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFC);
        if (!containsArabic(text)) {
            return text;
        }
        try {
            String shaped = new ArabicShaping(ArabicShaping.LETTERS_SHAPE
                    | ArabicShaping.TEXT_DIRECTION_LOGICAL).shape(text);
            Bidi bidi = new Bidi();
            bidi.setPara(shaped, Bidi.LEVEL_DEFAULT_RTL, null);
            return bidi.writeReordered(Bidi.DO_MIRRORING);
        } catch (ArabicShapingException e) {
            throw new IOException("Could not shape Arabic text for the report PDF", e);
        }
    }

    private static boolean containsArabic(String value) {
        return value.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.ARABIC);
    }

    private static String display(Double value, String unit) {
        if (!ReportFindings.known(value)) {
            return Lang.t(NO_DATA);
        }
        return switch (unit) {
            case "min" -> ReportFindings.duration(value);
            case "%" -> ReportFindings.number(value) + Lang.t("%");
            default -> (ReportFindings.number(value) + " " + unit).strip();
        };
    }

    private String ellipsize(String value, float width, float size) throws IOException {
        String text = value == null ? "" : value;
        if (measure(text, size) <= width) {
            return text;
        }
        while (!text.isEmpty() && measure(text + "...", size) > width) {
            text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
        }
        return text + "...";
    }

    private enum Alignment {
        LEFT, RIGHT, CENTER, AUTO
    }

    /** @param better 1 when a higher figure is better, -1 when a lower one is, 0 when neither */
    private record Kpi(String label, Double now, Double before, String unit, int better) {
    }
}
