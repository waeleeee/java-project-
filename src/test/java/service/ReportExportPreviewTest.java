package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Equipment;
import entity.MaintenanceRequest;
import entity.User;
import enums.EquipmentStatus;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import repository.ReportRepository;

class ReportExportPreviewTest {

    @Test
    void exportsUnicodeMultiPagePdfAndStructuredXlsx() throws Exception {
        LocalDate today = LocalDate.now();
        ReportFilter filter = new ReportFilter(today.minusDays(30), today, null, null, null, null);
        ReportExportMetadata metadata = new ReportExportMetadata(
                "MAINTENIX - REPORT PREVIEW - Atelier de Tunis", LocalDateTime.now(),
                "All equipment", "All locations", "All technicians", "All priorities");
        ReportKpis.Metrics current = ReportKpis.calculate(
                new ReportKpis.Raw(12, 3, 22, 15, 13, 3600), 86.5, 42.0, 73.25);
        ReportKpis.Metrics previous = ReportKpis.calculate(
                new ReportKpis.Raw(18, 2, 27, 13, 10, 4800), 105.0, null, 65.0);
        List<ReportRepository.EquipmentAggregate> equipmentRows = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            equipmentRows.add(new ReportRepository.EquipmentAggregate((long) i,
                    "REPORT PREVIEW - Équipement " + i + " / inspection du moteur",
                    "Atelier " + (i % 3 + 1),
                    i % 5, i * 30.0));
        }
        User technician = new User("sample-tech", "sample-tech@example.test", "unused",
                "Amel", "Technicien", RoleName.TECHNICIAN);
        technician.setId(1L);
        List<ReportService.TechnicianUtilization> technicianRows = List.of(
                new ReportService.TechnicianUtilization(technician, 480, 73.25, 65.0));
        Equipment equipment = new Equipment("REPORT PREVIEW - Équipement principal / inspection du moteur",
                "Report export preview", "SAMPLE-001", EquipmentStatus.OPERATIONAL, "Atelier de Tunis");
        User requester = new User("sample-requester", "requester@example.test", "unused",
                "Sami", "Demandeur", RoleName.EMPLOYEE);
        requester.setId(2L);
        List<MaintenanceRequest> requests = sampleRequests(today, equipment, requester);
        ReportService.ReportData report = new ReportService.ReportData(filter, current, previous,
                equipmentRows, technicianRows, requests, requests.size(), 1, 1);
        ReportExportMetadata exportMetadata = metadata;

        ByteArrayOutputStream pdfOutput = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            ReportPdfExporter exporter = new ReportPdfExporter(document);
            exporter.writeOverview(exportMetadata, filter, report);
            exporter.beginTable("Machines",
                    new String[]{"Equipment", "Location", "Failures", "Downtime (hours)"},
                    new float[]{269, 240, 120, 140}, new boolean[]{false, false, true, true});
            for (ReportRepository.EquipmentAggregate row : equipmentRows) {
                exporter.addTableRow(row.getName(), row.getLocation(), Long.toString(row.getFailures()),
                        String.format(java.util.Locale.ROOT, "%.2f", row.getDowntimeHours()));
            }
            exporter.finishTable();
            exporter.beginTable("Technicians",
                    new String[]{"Technician", "Scheduled hours", "Utilization (%)", "Previous utilization (%)"},
                    new float[]{269, 160, 170, 170}, new boolean[]{false, true, true, true});
            for (ReportService.TechnicianUtilization row : technicianRows) {
                exporter.addTableRow(row.getTechnician().getFullName(),
                        String.format(java.util.Locale.ROOT, "%.2f", row.getScheduledHours()),
                        String.format(java.util.Locale.ROOT, "%.2f", row.getUtilizationPercent()),
                        String.format(java.util.Locale.ROOT, "%.2f", row.getPreviousUtilizationPercent()));
            }
            exporter.finishTable();
            exporter.beginTable("Requests (" + requests.size() + ")",
                    new String[]{"ID", "Title", "Machine", "Location", "Priority", "Status",
                            "Requested by", "Created", "Type", "Deadline"},
                    new float[]{34, 141, 104, 76, 68, 80, 82, 62, 64, 58},
                    new boolean[]{true, false, false, false, false, false, false, false, false, false});
            for (MaintenanceRequest request : requests) {
                exporter.addTableRow(Long.toString(request.getId()), request.getTitle(),
                        request.getEquipment().getName(), request.getEquipment().getLocation(),
                        request.getPriority().getLabel(), statusLabel(request.getStatus()),
                        request.getRequester().getFullName(), request.getCreatedAt().toLocalDate().toString(),
                        "Corrective", request.getSlaDueAt().toLocalDate().toString());
            }
            exporter.finishTable();
            exporter.finish();
            document.save(pdfOutput);
        }
        byte[] pdfBytes = pdfOutput.toByteArray();
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertTrue(document.getNumberOfPages() >= 5);
            assertEquals(PDRectangle.A4.getHeight(), document.getPage(0).getMediaBox().getWidth(), 0.5);
            assertEquals(PDRectangle.A4.getWidth(), document.getPage(0).getMediaBox().getHeight(), 0.5);
            boolean embeddedFont = false;
            for (COSName name : document.getPage(0).getResources().getFontNames()) {
                PDFont font = document.getPage(0).getResources().getFont(name);
                embeddedFont |= font instanceof PDType0Font && font.isEmbedded();
            }
            assertTrue(embeddedFont);
            PDFTextStripper stripper = new PDFTextStripper();
            String allText = stripper.getText(document);
            assertTrue(allText.contains("Équipement"));
            assertTrue(allText.contains("In progress"));
            assertTrue(allText.contains("No data"));
            assertTrue(allText.contains("86.7%"));
            assertFalse(allText.contains("No data minutes"));
            assertFalse(containsArabic(allText));
            assertFalse(allText.contains("n/a"));
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = stripper.getText(document);
                assertTrue(pageText.contains("Page " + page + " of " + document.getNumberOfPages()));
                if (pageText.contains("Requests (")) {
                    assertTrue(pageText.contains("Title"));
                }
            }
        }

        ByteArrayOutputStream xlsxOutput = new ByteArrayOutputStream();
        try (ReportXlsxExporter exporter = new ReportXlsxExporter(exportMetadata, filter, report)) {
            exporter.addEquipmentRows(equipmentRows);
            exporter.addTechnicianRows(technicianRows);
            exporter.addRequestRows(requests, java.util.Map.of());
            exporter.write(xlsxOutput);
        }
        byte[] xlsxBytes = xlsxOutput.toByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertEquals(List.of("Summary", "Equipment", "Technicians", "Requests"),
                    List.of(workbook.getSheetName(0), workbook.getSheetName(1),
                            workbook.getSheetName(2), workbook.getSheetName(3)));
            var requestSheet = workbook.getSheet("Requests");
            assertEquals(requests.size(), requestSheet.getLastRowNum());
            assertTrue(requestSheet.getPaneInformation().isFreezePane());
            assertTrue(requestSheet.getCTWorksheet().isSetAutoFilter());
            assertEquals(CellType.NUMERIC, requestSheet.getRow(1).getCell(0).getCellType());
            assertEquals(CellType.NUMERIC, requestSheet.getRow(1).getCell(7).getCellType());
            String title = requestSheet.getRow(1).getCell(1).getStringCellValue();
            assertTrue(title.contains("Équipement") && title.contains("inspection du moteur"));
            assertFalse(containsArabic(title));
            assertFalse(requestSheet.isRightToLeft());
            assertEquals(0.7325, workbook.getSheet("Technicians").getRow(1).getCell(2).getNumericCellValue(), 1e-9);
            assertEquals("No data", workbook.getSheet("Summary").getRow(11).getCell(3).getStringCellValue());
        }
        writePreviewFiles(pdfBytes, xlsxBytes);
    }

    private static List<MaintenanceRequest> sampleRequests(LocalDate today, Equipment equipment, User requester) {
        List<MaintenanceRequest> requests = new ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            MaintenanceRequest request = new MaintenanceRequest();
            request.setId((long) i);
            request.setTitle("REPORT PREVIEW - Équipement " + i + " - courroie / inspection du moteur");
            request.setEquipment(equipment);
            request.setRequester(requester);
            request.setPriority(i % 4 == 0 ? Priority.CRITICAL : Priority.HIGH);
            request.setStatus(i == 1 ? RequestStatus.IN_PROGRESS
                    : i % 3 == 0 ? RequestStatus.COMPLETED : RequestStatus.ASSIGNED);
            request.setCreatedAt(today.minusDays(i % 30).atTime(8, 30));
            request.setSlaDueAt(today.plusDays(i % 7).atTime(16, 0));
            requests.add(request);
        }
        return requests;
    }

    private static String statusLabel(RequestStatus status) {
        String label = status.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(label.charAt(0)) + label.substring(1);
    }

    private static boolean containsArabic(String value) {
        return value.codePoints().anyMatch(codePoint ->
                Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.ARABIC);
    }

    private static void writePreviewFiles(byte[] pdf, byte[] xlsx) throws IOException {
        String directory = System.getenv("MAINTENIX_REPORT_SAMPLE_DIR");
        if (directory == null || directory.isBlank()) {
            return;
        }
        Path output = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(output);
        Files.write(output.resolve("maintenix-report-preview.pdf"), pdf,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        Files.write(output.resolve("maintenix-report-preview.xlsx"), xlsx,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFRenderer renderer = new PDFRenderer(document);
            for (int pageIndex : new int[]{0, 1, 2}) {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, 120);
                Path imagePath = output.resolve("maintenix-report-preview-page-" + (pageIndex + 1) + ".png");
                if (!ImageIO.write(image, "png", imagePath.toFile())) {
                    throw new IOException("Could not write rendered report preview image");
                }
            }
        }
    }
}
