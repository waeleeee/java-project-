package service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import repository.ReportRepository;
import util.Dates;

/** Turns the figures of a report into a few sentences a manager can act on. */
final class ReportFindings {
    static final Comparator<ReportRepository.EquipmentAggregate> WORST_LAST =
            Comparator.comparingLong(ReportRepository.EquipmentAggregate::getFailures)
                    .thenComparingDouble(ReportRepository.EquipmentAggregate::getDowntimeHours);
    private static final double WORTH_SAYING = 5;

    private ReportFindings() {
    }

    static List<String> of(ReportKpis.Metrics now, ReportKpis.Metrics before,
                           List<ReportRepository.EquipmentAggregate> equipment) {
        List<String> findings = new ArrayList<>();
        equipment.stream().filter(e -> e.getFailures() > 1)
                .max(WORST_LAST)
                .ifPresent(e -> findings.add(e.getName() + " failed most: " + e.getFailures() + " of " + now.getFailures()
                        + " breakdowns" + (e.getDowntimeHours() > 0
                                ? " and " + number(e.getDowntimeHours()) + " h of downtime." : ".")));
        if (known(now.getSlaCompliancePercent())) {
            double points = known(before.getSlaCompliancePercent())
                    ? now.getSlaCompliancePercent() - before.getSlaCompliancePercent() : 0;
            findings.add(number(now.getSlaCompliancePercent()) + "% of the deadlines were met"
                    + (Math.abs(points) < WORTH_SAYING ? "." : ", " + number(Math.abs(points)) + " points "
                            + (points > 0 ? "better" : "worse") + " than in the period before."));
        }
        if (known(now.getMttrMinutes())) {
            double change = known(before.getMttrMinutes()) && before.getMttrMinutes() > 0
                    ? (now.getMttrMinutes() - before.getMttrMinutes()) * 100 / before.getMttrMinutes() : 0;
            findings.add("A repair takes " + duration(now.getMttrMinutes()) + " on average"
                    + (Math.abs(change) < WORTH_SAYING ? "." : ", " + Math.round(Math.abs(change)) + "% "
                            + (change < 0 ? "faster" : "slower") + " than before."));
        }
        if (findings.isEmpty()) {
            findings.add(now.getBacklog() == 0 ? "No request matches these filters, or none has been completed yet."
                    : now.getBacklog() + (now.getBacklog() == 1 ? " request is" : " requests are")
                            + " open and none has been completed yet.");
        }
        return findings;
    }

    static boolean known(Double value) {
        return value != null && Double.isFinite(value);
    }

    static String duration(double minutes) {
        return Dates.duration((int) Math.round(minutes));
    }

    /** One decimal at most: 86.666 -> "86.7", 12.0 -> "12". */
    static String number(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
