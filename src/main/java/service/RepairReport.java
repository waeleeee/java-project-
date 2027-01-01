package service;

import enums.ImmediateResult;

/**
 * What the technician must explain to finish a repair: either a known solution, or the cause, a title and the steps of
 * a new one; then the result and how it was checked.
 */
public record RepairReport(Long solutionId, String cause, String title, String steps, ImmediateResult result,
                           String check) {
    boolean isEmpty() {
        return solutionId == null && blank(cause) && blank(title) && blank(steps) && result == null && blank(check);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
