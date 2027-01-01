package service;

import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.ArabicShapingException;
import com.ibm.icu.text.Bidi;
import entity.MaintenanceRequest;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import repository.ReportRepository;

final class ReportPdfExporter {
    private static final float PAGE_WIDTH = PDRectangle.A4.getHeight();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getWidth();
    private static final PDRectangle LANDSCAPE_A4 = new PDRectangle(PAGE_WIDTH, PAGE_HEIGHT);
    private static final float MARGIN = 32;
    private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;
    private static final float BOTTOM = 34;
    private static final Color NAVY = new Color(28, 48, 75);
    private static final Color BLUE = new Color(56, 112, 170);
    private static final Color TEAL = new Color(48, 143, 144);
    private static final Color PALE_BLUE = new Color(232, 240, 248);
    private static final Color PALE_GRAY = new Color(246, 248, 250);
    private static final Color BORDER = new Color(196, 207, 218);
    private static final Color TEXT = new Color(38, 48, 59);
    private static final Color MUTED = new Color(94, 108, 123);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);
    private static final float BODY_SIZE = 8;
    private static final float BODY_LEADING = 10;

    private final PDDocument document;
    private final PDType0Font font;
    private PDPageContentStream content;
    private float y;
    private String organizationName;
    private String tableTitle;
    private String[] tableHeaders;
    private float[] columnWidths;
    private boolean[] rightAligned;
    private boolean tableHasRows;
    private int rowNumber;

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
        organizationName = metadata.organizationName();
        newPage("Summary");

        drawText("Period: " + filter.fromDate() + " to " + filter.toDate(),
                MARGIN, y, 9, TEXT, Alignment.LEFT, CONTENT_WIDTH * 0.62f);
        drawText("Generated: " + DATE_TIME.format(metadata.generatedAt()),
                MARGIN + CONTENT_WIDTH * 0.62f, y, 9, TEXT, Alignment.RIGHT, CONTENT_WIDTH * 0.38f);
        y -= 15;
        drawText("Equipment: " + metadata.equipmentName()
                        + "    Location: " + metadata.location(),
                MARGIN, y, 8, TEXT, Alignment.AUTO, CONTENT_WIDTH);
        y -= 13;
        drawText("Technician: " + metadata.technicianName()
                        + "    Priority: " + metadata.priorityName(),
                MARGIN, y, 8, TEXT, Alignment.AUTO, CONTENT_WIDTH);
        y -= 21;

        drawText("Key performance indicators", MARGIN, y, 11, NAVY, Alignment.LEFT, CONTENT_WIDTH);
        y -= 10;
        drawKpiCards(report.getMetrics(), report.getPreviousMetrics());
        y -= 10;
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
        rowNumber = 0;
        newPage(title);
        drawTableHeader();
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
            List<String> lines = wrap(values[i], columnWidths[i] - 9, BODY_SIZE);
            wrapped.add(lines);
            maxLines = Math.max(maxLines, lines.size());
        }
        float rowHeight = maxLines * BODY_LEADING + 7;
        if (y - rowHeight < BOTTOM) {
            newPage(tableTitle + " (continued)");
            drawTableHeader();
        }

        float x = MARGIN;
        float rowTop = y;
        for (int i = 0; i < values.length; i++) {
            float cellHeight = rowHeight;
            content.setNonStrokingColor(rowNumber % 2 == 0 ? Color.WHITE : PALE_GRAY);
            content.addRect(x, rowTop - cellHeight, columnWidths[i], cellHeight);
            content.fill();
            content.setStrokingColor(BORDER);
            content.setLineWidth(0.45f);
            content.addRect(x, rowTop - cellHeight, columnWidths[i], cellHeight);
            content.stroke();

            float baseline = rowTop - 12;
            for (String line : wrapped.get(i)) {
                drawText(line, x + 4, baseline, BODY_SIZE, TEXT,
                        rightAligned[i] ? Alignment.RIGHT : Alignment.AUTO, columnWidths[i] - 8);
                baseline -= BODY_LEADING;
            }
            x += columnWidths[i];
        }
        y -= rowHeight;
        rowNumber++;
        tableHasRows = true;
    }

    void finishTable() throws IOException {
        if (tableHeaders == null) {
            return;
        }
        if (!tableHasRows) {
            String[] noData = new String[tableHeaders.length];
            noData[0] = "No data";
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
                drawText(footer, "Page " + (pageIndex + 1) + " of " + pageCount,
                        PAGE_WIDTH - MARGIN - 100, 18, 8, MUTED, Alignment.RIGHT, 100);
            }
        }
    }

    private void drawKpiCards(ReportKpis.Metrics current, ReportKpis.Metrics previous) throws IOException {
        float gap = 8;
        float cardWidth = (CONTENT_WIDTH - gap * 3) / 4;
        float cardHeight = 57;
        List<KpiCard> cards = List.of(
                new KpiCard("Backlog", current.getBacklog(), previous.getBacklog(), "requests"),
                new KpiCard("MTTR", current.getMttrMinutes(), previous.getMttrMinutes(), "minutes"),
                new KpiCard("Response time", current.getResponseMinutes(), previous.getResponseMinutes(), "minutes"),
                new KpiCard("SLA compliance", current.getSlaCompliancePercent(),
                        previous.getSlaCompliancePercent(), "%"),
                new KpiCard("Preventive requests", current.getPreventiveRatioPercent(),
                        previous.getPreventiveRatioPercent(), "%"),
                new KpiCard("Corrective failures", current.getFailures(), previous.getFailures(), "requests"),
                new KpiCard("Downtime", current.getDowntimeHours(), previous.getDowntimeHours(), "hours"),
                new KpiCard("Technician utilization", current.getTechnicianUtilizationPercent(),
                        previous.getTechnicianUtilizationPercent(), "%"));

        for (int index = 0; index < cards.size(); index++) {
            int row = index / 4;
            int column = index % 4;
            float x = MARGIN + column * (cardWidth + gap);
            float top = y - row * (cardHeight + gap);
            content.setNonStrokingColor(row == 0 ? PALE_BLUE : PALE_GRAY);
            content.addRect(x, top - cardHeight, cardWidth, cardHeight);
            content.fill();
            content.setStrokingColor(BORDER);
            content.setLineWidth(0.6f);
            content.addRect(x, top - cardHeight, cardWidth, cardHeight);
            content.stroke();
            KpiCard card = cards.get(index);
            drawText(card.label(), x + 7, top - 13, 8, NAVY, Alignment.LEFT, cardWidth - 14);
            drawText(displayWithUnit(card.current(), card.unit()),
                    x + 7, top - 28, 11, TEXT, Alignment.LEFT, cardWidth - 14);
            drawText("Previous: " + displayWithUnit(card.previous(), card.unit()),
                    x + 7, top - 41, 7, MUTED, Alignment.LEFT, cardWidth - 14);
            drawText(trend(card.current(), card.previous()),
                    x + 7, top - 52, 7, BLUE, Alignment.LEFT, cardWidth - 14);
        }
        y -= cardHeight * 2 + gap + 2;
    }

    private void drawCharts(ReportKpis.Metrics current, ReportKpis.Metrics previous,
                            List<ReportRepository.EquipmentAggregate> equipment) throws IOException {
        float gap = 12;
        float panelWidth = (CONTENT_WIDTH - gap) / 2;
        float panelHeight = 111;
        float top = y;
        drawPanel(MARGIN, top, panelWidth, panelHeight);
        drawPanel(MARGIN + panelWidth + gap, top, panelWidth, panelHeight);
        drawText("Period comparison", MARGIN + 8, top - 14, 9, NAVY, Alignment.LEFT, panelWidth - 16);
        content.setNonStrokingColor(BLUE);
        content.addRect(MARGIN + 8, top - 30, 8, 4);
        content.fill();
        drawText("Current", MARGIN + 20, top - 27, 7, MUTED, Alignment.LEFT, 40);
        content.setNonStrokingColor(TEAL);
        content.addRect(MARGIN + 65, top - 30, 8, 4);
        content.fill();
        drawText("Previous", MARGIN + 77, top - 27, 7, MUTED, Alignment.LEFT, 50);

        String[] labels = {"SLA compliance", "Preventive requests", "Technician utilization"};
        Double[] currentValues = {current.getSlaCompliancePercent(), current.getPreventiveRatioPercent(),
                current.getTechnicianUtilizationPercent()};
        Double[] previousValues = {previous.getSlaCompliancePercent(), previous.getPreventiveRatioPercent(),
                previous.getTechnicianUtilizationPercent()};
        float labelWidth = 112;
        float barWidth = panelWidth - labelWidth - 40;
        for (int i = 0; i < labels.length; i++) {
            float rowTop = top - 40 - i * 20;
            drawText(labels[i], MARGIN + 8, rowTop, 7, TEXT, Alignment.LEFT, labelWidth - 10);
            drawBar(MARGIN + labelWidth, rowTop - 1, barWidth, currentValues[i], BLUE);
            drawBar(MARGIN + labelWidth, rowTop - 9, barWidth, previousValues[i], TEAL);
            drawText(chartValue(currentValues[i]), MARGIN + labelWidth + barWidth + 4, rowTop - 1,
                    6.5f, MUTED, Alignment.LEFT, 30);
        }

        float secondX = MARGIN + panelWidth + gap;
        drawText("Corrective failures by equipment", secondX + 8, top - 14, 9, NAVY,
                Alignment.LEFT, panelWidth - 16);
        List<ReportRepository.EquipmentAggregate> topEquipment = equipment.stream().limit(5).toList();
        long maxFailures = topEquipment.stream().mapToLong(ReportRepository.EquipmentAggregate::getFailures)
                .max().orElse(0);
        if (topEquipment.isEmpty() || maxFailures == 0) {
            drawText("No data", secondX + 8, top - 43, 8, MUTED, Alignment.LEFT, panelWidth - 16);
        } else {
            float chartLabelWidth = 116;
            float chartBarWidth = panelWidth - chartLabelWidth - 35;
            for (int i = 0; i < topEquipment.size(); i++) {
                ReportRepository.EquipmentAggregate row = topEquipment.get(i);
                float rowTop = top - 32 - i * 15;
                drawText(ellipsize(row.getName(), chartLabelWidth - 8, 7),
                        secondX + 8, rowTop, 7, TEXT, Alignment.AUTO, chartLabelWidth - 8);
                float width = chartBarWidth * row.getFailures() / maxFailures;
                content.setNonStrokingColor(BLUE);
                content.addRect(secondX + chartLabelWidth, rowTop - 6, width, 6);
                content.fill();
                drawText(Long.toString(row.getFailures()), secondX + chartLabelWidth + chartBarWidth + 3,
                        rowTop, 7, MUTED, Alignment.LEFT, 25);
            }
        }
        y = top - panelHeight - 5;
    }

    private void drawBar(float x, float baseline, float maxWidth, Double value, Color color) throws IOException {
        if (value == null || !Double.isFinite(value)) {
            drawText("No data", x, baseline, 6.5f, MUTED, Alignment.LEFT, maxWidth);
            return;
        }
        float width = maxWidth * (float) Math.max(0, Math.min(100, value)) / 100f;
        content.setNonStrokingColor(color);
        content.addRect(x, baseline - 4, width, 4);
        content.fill();
    }

    private void drawTableHeader() throws IOException {
        float rowHeight = 23;
        float x = MARGIN;
        for (int i = 0; i < tableHeaders.length; i++) {
            content.setNonStrokingColor(NAVY);
            content.addRect(x, y - rowHeight, columnWidths[i], rowHeight);
            content.fill();
            content.setStrokingColor(Color.WHITE);
            content.setLineWidth(0.5f);
            content.addRect(x, y - rowHeight, columnWidths[i], rowHeight);
            content.stroke();
            drawText(tableHeaders[i], x + 4, y - 15, 7.5f, Color.WHITE,
                    rightAligned[i] ? Alignment.RIGHT : Alignment.LEFT, columnWidths[i] - 8);
            x += columnWidths[i];
        }
        y -= rowHeight;
    }

    private void drawPanel(float x, float top, float width, float height) throws IOException {
        content.setNonStrokingColor(PALE_GRAY);
        content.addRect(x, top - height, width, height);
        content.fill();
        content.setStrokingColor(BORDER);
        content.setLineWidth(0.6f);
        content.addRect(x, top - height, width, height);
        content.stroke();
    }

    private void newPage(String section) throws IOException {
        closePage();
        PDPage page = new PDPage(LANDSCAPE_A4);
        document.addPage(page);
        content = new PDPageContentStream(document, page);
        y = PAGE_HEIGHT - 27;
        drawText(organizationName == null ? "MAINTENIX" : organizationName,
                MARGIN, y, 14, NAVY, Alignment.AUTO, CONTENT_WIDTH * 0.62f);
        drawText("Maintenance report", MARGIN + CONTENT_WIDTH * 0.64f,
                y, 12, NAVY, Alignment.RIGHT, CONTENT_WIDTH * 0.36f);
        y -= 15;
        drawText(section, MARGIN, y, 8, MUTED, Alignment.LEFT, CONTENT_WIDTH);
        content.setStrokingColor(BORDER);
        content.setLineWidth(0.8f);
        content.moveTo(MARGIN, y - 7);
        content.lineTo(PAGE_WIDTH - MARGIN, y - 7);
        content.stroke();
        y -= 20;
    }

    private void closePage() throws IOException {
        if (content != null) {
            content.close();
            content = null;
        }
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

    private String displayValue(Number value) {
        if (value == null || (value instanceof Double number && !Double.isFinite(number))) {
            return "No data";
        }
        if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
            return value.toString();
        }
        return String.format(Locale.ROOT, "%.2f", value.doubleValue());
    }

    private String displayWithUnit(Number value, String unit) {
        if (!hasNumber(value)) {
            return "No data";
        }
        return "%".equals(unit) ? displayValue(value) + "%" : displayValue(value) + " " + unit;
    }

    private String trend(Number current, Number previous) {
        if (!hasNumber(current) || !hasNumber(previous)) {
            return "No data";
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
        return direction + String.format(Locale.ROOT, "%.1f%% vs previous", Math.abs(now - before) * 100 / Math.abs(before));
    }

    private static boolean hasNumber(Number value) {
        return value != null && (!(value instanceof Double number) || Double.isFinite(number));
    }

    private static String chartValue(Double value) {
        return value == null || !Double.isFinite(value)
                ? "No data" : String.format(Locale.ROOT, "%.0f%%", value);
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

    private record KpiCard(String label, Number current, Number previous, String unit) {
    }
}
