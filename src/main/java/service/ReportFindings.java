package service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import repository.ReportRepository;
import util.Dates;
import util.Lang;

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
                .ifPresent(e -> findings.add(Lang.t(e.getDowntimeHours() > 0
                        ? "{0} failed most: {1} of {2} breakdowns and {3} h of downtime."
                        : "{0} failed most: {1} of {2} breakdowns.", e.getName(), e.getFailures(), now.getFailures(),
                        number(e.getDowntimeHours()))));
        if (known(now.getSlaCompliancePercent())) {
            double points = known(before.getSlaCompliancePercent())
                    ? now.getSlaCompliancePercent() - before.getSlaCompliancePercent() : 0;
            findings.add(Lang.t(Math.abs(points) < WORTH_SAYING ? "{0}% of the deadlines were met."
                    : points > 0 ? "{0}% of the deadlines were met, {1} points better than in the period before."
                    : "{0}% of the deadlines were met, {1} points worse than in the period before.",
                    number(now.getSlaCompliancePercent()), number(Math.abs(points))));
        }
        if (known(now.getMttrMinutes())) {
            double change = known(before.getMttrMinutes()) && before.getMttrMinutes() > 0
                    ? (now.getMttrMinutes() - before.getMttrMinutes()) * 100 / before.getMttrMinutes() : 0;
            findings.add(Lang.t(Math.abs(change) < WORTH_SAYING ? "A repair takes {0} on average."
                    : change < 0 ? "A repair takes {0} on average, {1}% faster than before."
                    : "A repair takes {0} on average, {1}% slower than before.",
                    duration(now.getMttrMinutes()), Math.round(Math.abs(change))));
        }
        if (findings.isEmpty()) {
            findings.add(Lang.t(now.getBacklog() == 0 ? "No request matches these filters, or none has been completed yet."
                    : now.getBacklog() == 1 ? "{0} request is open and none has been completed yet."
                    : "{0} requests are open and none has been completed yet.", now.getBacklog()));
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
        text = text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
        return Lang.current() == Lang.FRENCH ? text.replace('.', ',') : text;
    }
}
