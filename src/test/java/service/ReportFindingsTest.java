package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import repository.ReportRepository.EquipmentAggregate;

class ReportFindingsTest {
    private static final ReportKpis.Raw EMPTY = new ReportKpis.Raw(0, 0, 0, 0, 0, 0);

    @Test
    void theFiguresBecomeSentences() {
        ReportKpis.Metrics now = ReportKpis.calculate(new ReportKpis.Raw(12, 3, 22, 15, 13, 3600), 86.5, 42.0, 73.25);
        ReportKpis.Metrics before = ReportKpis.calculate(new ReportKpis.Raw(18, 2, 27, 13, 10, 4800), 105.0, null, 65.0);
        List<String> findings = ReportFindings.of(now, before, List.of(
                new EquipmentAggregate(1L, "Press", "A", 2, 600), new EquipmentAggregate(2L, "Compressor", "B", 5, 90)));
        assertEquals("Compressor failed most: 5 of 22 breakdowns and 1.5 h of downtime.", findings.get(0));
        assertEquals("86.7% of the deadlines were met, 9.7 points better than in the period before.", findings.get(1));
        assertEquals("A repair takes 1 h 27 min on average, 18% faster than before.", findings.get(2));
    }

    @Test
    void nothingIsInventedWithoutData() {
        ReportKpis.Metrics nothing = ReportKpis.calculate(EMPTY, null, null, Double.NaN);
        assertEquals(List.of("No request matches these filters, or none has been completed yet."),
                ReportFindings.of(nothing, nothing, List.of()));
        ReportKpis.Metrics open = ReportKpis.calculate(new ReportKpis.Raw(1, 0, 0, 0, 0, 0), null, null, Double.NaN);
        assertTrue(ReportFindings.of(open, nothing, List.of()).get(0).startsWith("1 request is open"));
    }
}
