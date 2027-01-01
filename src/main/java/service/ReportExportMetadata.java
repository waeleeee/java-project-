package service;

import java.time.LocalDateTime;

record ReportExportMetadata(
        String organizationName,
        LocalDateTime generatedAt,
        String equipmentName,
        String location,
        String technicianName,
        String priorityName) {
}
