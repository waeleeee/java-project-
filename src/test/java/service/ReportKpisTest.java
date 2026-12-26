package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class ReportKpisTest {
    @Test
    void computesAveragesRatesDowntimeAndFailureCounts() {
        ReportKpis.Metrics metrics = ReportKpis.calculate(
                new ReportKpis.Raw(3, 2, 4, 5, 4, 180),
                ReportKpis.averageMinutes(300, 5),
                ReportKpis.averageMinutes(150, 5),
                62.5);

        assertEquals(3, metrics.getBacklog());
        assertEquals(60.0, metrics.getMttrMinutes());
        assertEquals(30.0, metrics.getResponseMinutes());
        assertEquals(80.0, metrics.getSlaCompliancePercent());
        assertEquals(100.0 / 3.0, metrics.getPreventiveRatioPercent());
        assertEquals(4, metrics.getFailures());
        assertEquals(3.0, metrics.getDowntimeHours());
        assertEquals(62.5, metrics.getTechnicianUtilizationPercent());
    }

    @Test
    void returnsNoAverageOrRateWhenThereAreNoSamples() {
        ReportKpis.Metrics metrics = ReportKpis.calculate(
                new ReportKpis.Raw(0, 0, 0, 0, 0, 0),
                ReportKpis.averageMinutes(0, 0),
                ReportKpis.averageMinutes(0, 0),
                Double.NaN);

        assertNull(metrics.getMttrMinutes());
        assertNull(metrics.getResponseMinutes());
        assertNull(metrics.getSlaCompliancePercent());
        assertNull(metrics.getPreventiveRatioPercent());
        assertNull(metrics.getTechnicianUtilizationPercent());
        assertNull(ReportKpis.technicianUtilizationPercent(10, 0));
    }

    @Test
    void technicianUtilizationUsesFortyHoursPerCalendarWeek() {
        assertEquals(100.0, ReportKpis.technicianUtilizationPercent(40 * 60, 7));
        assertEquals(50.0, ReportKpis.technicianUtilizationPercent(20 * 60, 7));
    }
}
