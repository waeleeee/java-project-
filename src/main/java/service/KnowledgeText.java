package service;

/** Validation shared by the knowledge services. */
final class KnowledgeText {
    private KnowledgeText() {
    }

    static String required(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        if (value.trim().length() > max) {
            throw new IllegalArgumentException(label + " must be " + max + " characters or fewer");
        }
        return value.trim();
    }
}
