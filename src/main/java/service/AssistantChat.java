package service;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** The conversation about one intervention. It lives in the session of the person who talks. */
public final class AssistantChat implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final int MAX_LINES = 40;

    public static final class Line implements Serializable {
        private static final long serialVersionUID = 1L;
        private final boolean mine;
        private final String text;
        private final ArrayList<String> items;
        private final boolean numbered;
        private final Long askedSymptomId;
        private boolean description;

        private Line(boolean mine, String text, List<String> items, boolean numbered, Long askedSymptomId) {
            this.mine = mine;
            this.text = text;
            this.items = new ArrayList<>(items);
            this.numbered = numbered;
            this.askedSymptomId = askedSymptomId;
        }

        /** True for the person, false for the assistant. */
        public boolean isMine() { return mine; }
        public String getText() { return text; }
        public List<String> getItems() { return items; }
        public boolean isNumbered() { return numbered; }
        /** The symptom a yes or no would answer. */
        public Long getAskedSymptomId() { return askedSymptomId; }
    }

    private final ArrayList<Line> lines = new ArrayList<>();

    private final HashSet<Long> unknown = new HashSet<>();

    public synchronized List<Line> getLines() { return List.copyOf(lines); }

    public synchronized boolean isEmpty() { return lines.isEmpty(); }

    synchronized void say(String text) {
        add(new Line(true, text, List.of(), false, null));
    }

    synchronized void reply(String text, List<String> items, boolean numbered, Long askedSymptomId) {
        add(new Line(false, text, items, numbered, askedSymptomId));
    }

    private void add(Line line) {
        lines.add(line);
        if (lines.size() > MAX_LINES) {
            lines.remove(0);
        }
    }

    /** The last thing said describes the machine, so it counts when past problems are compared. */
    synchronized void keepAsDescription() {
        lines.get(lines.size() - 1).description = true;
    }

    public synchronized String described() {
        return String.join(" ", lines.stream().filter(l -> l.description).map(Line::getText).toList());
    }

    /** The person could not tell: this check is not asked again. */
    synchronized void doNotAskAgain(Long symptomId) { unknown.add(symptomId); }

    synchronized boolean isUnknown(Long symptomId) { return unknown.contains(symptomId); }

    synchronized Long pendingSymptomId() {
        return lines.isEmpty() ? null : lines.get(lines.size() - 1).askedSymptomId;
    }
}
