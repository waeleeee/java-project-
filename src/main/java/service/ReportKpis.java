package service;

public final class ReportKpis {
    private ReportKpis() {
    }

    public record Raw(long backlog, long preventiveRequests, long correctiveRequests,
                      long completedRequests, long slaCompliantRequests, double downtimeMinutes) {
    }

    public static class Metrics {
        private final long backlog;
        private final long preventiveRequests;
        private final long correctiveRequests;
        private final long failures;
        private final Double mttrMinutes;
        private final Double responseMinutes;
        private final Double slaCompliancePercent;
        private final Double preventiveRatioPercent;
        private final double downtimeHours;
        private final Double technicianUtilizationPercent;

        private Metrics(Raw raw, Double mttrMinutes, Double responseMinutes, double averageUtilizationPercent) {
            this.backlog = raw.backlog();
            this.preventiveRequests = raw.preventiveRequests();
            this.correctiveRequests = raw.correctiveRequests();
            this.failures = raw.correctiveRequests();
            this.mttrMinutes = mttrMinutes;
            this.responseMinutes = responseMinutes;
            this.slaCompliancePercent = percentage(raw.slaCompliantRequests(), raw.completedRequests());
            this.preventiveRatioPercent = percentage(raw.preventiveRequests(),
                    raw.preventiveRequests() + raw.correctiveRequests());
            this.downtimeHours = raw.downtimeMinutes() / 60.0;
            this.technicianUtilizationPercent = Double.isFinite(averageUtilizationPercent)
                    ? averageUtilizationPercent : null;
        }

        public long getBacklog() { return backlog; }
        public long getPreventiveRequests() { return preventiveRequests; }
        public long getCorrectiveRequests() { return correctiveRequests; }
        public long getFailures() { return failures; }
        public Double getMttrMinutes() { return mttrMinutes; }
        public Double getResponseMinutes() { return responseMinutes; }
        public String getMttrText() { return ReportFindings.known(mttrMinutes) ? ReportFindings.duration(mttrMinutes) : null; }
        public String getResponseText() {
            return ReportFindings.known(responseMinutes) ? ReportFindings.duration(responseMinutes) : null;
        }
        public Double getSlaCompliancePercent() { return slaCompliancePercent; }
        public Double getPreventiveRatioPercent() { return preventiveRatioPercent; }
        public double getDowntimeHours() { return downtimeHours; }
        public Double getTechnicianUtilizationPercent() { return technicianUtilizationPercent; }
    }

    public static Metrics calculate(Raw raw, Double mttrMinutes, Double responseMinutes,
                                    double averageUtilizationPercent) {
        if (raw == null) {
            throw new IllegalArgumentException("Report aggregates are required");
        }
        return new Metrics(raw, mttrMinutes, responseMinutes, averageUtilizationPercent);
    }

    public static Double averageMinutes(double totalMinutes, long sampleCount) {
        return sampleCount == 0 ? null : totalMinutes / sampleCount;
    }

    public static Double percentage(long numerator, long denominator) {
        return denominator == 0 ? null : numerator * 100.0 / denominator;
    }

    public static Double technicianUtilizationPercent(long scheduledMinutes, long periodDays) {
        if (periodDays <= 0) {
            return null;
        }
        double availableMinutes = 40 * 60.0 * periodDays / 7.0;
        return scheduledMinutes * 100.0 / availableMinutes;
    }

    public static double downtimeHours(double downtimeMinutes) {
        return downtimeMinutes / 60.0;
    }
}
