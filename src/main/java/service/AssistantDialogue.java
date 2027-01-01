package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import entity.Symptom;
import enums.RequestStatus;
import enums.RoleName;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import knowledge.ProblemText;
import service.RepairAssistant.Advice;
import service.RepairAssistant.Memory;
import service.RepairAssistant.Option;
import util.Db;

/**
 * Talks with the technician. It recognises what was said with word lists (English, French and some Tunisian), takes its
 * facts from RepairAssistant only, and says so when it does not know. It is not a language model.
 */
public class AssistantDialogue {
    private static final int MAX_MESSAGE = 300;
    private final RepairAssistant assistant = new RepairAssistant();
    private final DiagnosisService diagnosis = new DiagnosisService();

    /** Words that reveal what the person wants, tried in this order. */
    private enum Topic {
        FAILED("did not work", "didn't work", "not fixed", "not solved", "still the same", "still does not work", "still doesn't work", "still not working", "still broken", "another idea",
                "other idea", "something else", "another cause", "other cause", "autre cause", "autre chose", "ca marche pas",
                "toujours pareil", "ma mchetch", "mamchetch", "مخدمتش"),
        DONE("i replaced", "i changed", "i fixed", "i repaired", "it is fixed", "works now", "it works", "done", "finished",
                "j'ai change", "j'ai remplace", "j'ai repare", "c'est bon", "sala7t", "sala7tha", "badalt", "badaltha", "صلحت"),
        NOT_KNOWN("how long", "how much", "price", "cost", "tools", "combien", "prix", "outils", "9adech", "قداش"),
        SAFETY("danger", "dangerous", "safe", "safety", "securite", "dangereux"),
        WHY("why", "pourquoi", "3lech", "3leh", "alech", "how do you know", "are you sure", "how sure", "tu es sur", "علاش"),
        HISTORY("before", "history", "happened", "last time", "already", "deja", "historique", "avant", "9bal", "قبل"),
        NOTHING("nothing", "don't know", "dont know", "no idea", "not sure", "rien", "sais pas", "aucune idee", "ma na3refch",
                "mana3refch", "mana3rech", "ma naarech", "walou", "ما نعرفش"),
        HOW("what should i do", "what do i do", "what can i do", "what now", "how", "steps", "fix", "repair", "solution",
                "que faire", "quoi faire", "comment", "etapes", "kifeh", "kifech", "nsala7", "chna3mel", "chnaamel", "كيفاش",
                "شنوة نعمل"),
        CAUSE("what is wrong", "what's wrong", "problem", "cause", "diagnosis", "probleme", "panne", "mochkla", "mochkel",
                "machkel", "مشكلة"),
        HELP("help", "what can you do", "who are you", "aide", "chkoun enti"),
        THANKS("thanks", "thank you", "merci", "aychek", "3aychek", "شكرا"),
        GREETING("hello", "hi", "hey", "good morning", "salut", "bonjour", "bonsoir", "salem", "salam", "aslema", "3aslema",
                "ahla", "سلام");

        private final List<String> phrases;

        Topic(String... phrases) {
            this.phrases = java.util.Arrays.stream(phrases).map(AssistantDialogue::plain).toList();
        }

        static Topic of(String plain) {
            for (Topic topic : values()) {
                if (topic.phrases.stream().anyMatch(plain::contains)) {
                    return topic;
                }
            }
            return null;
        }
    }

    private static final Set<String> YES = Set.of("yes", "yep", "yeah", "oui", "ey", "eyh", "ay", "iyeh", "correct", "نعم", "اي");
    private static final Set<String> NO = Set.of("no", "nope", "non", "le", "la", "لا");
    private static final Set<String> NEGATIONS = Set.of("not", "no", "never", "without", "t", "pas", "aucun", "aucune", "sans",
            "famech", "mafamech", "mafamma", "ماثماش");
    private static final Set<String> QUESTIONS = Set.of("what", "why", "how", "when", "which", "where", "who", "is", "does",
            "do", "can", "should", "quoi", "pourquoi", "comment", "quel", "quelle", "est", "kifeh", "3lech", "chnowa");

    /** A symptom recognised in a message. */
    private record Sign(Symptom symptom, boolean present, boolean sure) {
    }

    /** First words of the assistant, before anything was typed. */
    public void open(AssistantChat chat, Advice advice, String firstName) {
        reply(chat, "Hello " + firstName + ". " + opinion(advice), advice);
    }

    public void answer(AssistantChat chat, Intervention work, String typed, String firstName, Long userId, RoleName role) {
        if (typed == null || typed.isBlank()) {
            throw new IllegalArgumentException("Write something to the assistant");
        }
        String message = typed.strip().substring(0, Math.min(MAX_MESSAGE, typed.strip().length()));
        MaintenanceRequest request = work.getMaintenanceRequest();
        Db.tx(() -> {
            Long pending = chat.pendingSymptomId();
            Advice before = assistant.advise(request, chat.described(), userId, role);
            chat.say(message);
            if (before.getView().getType() == null) {
                chat.reply("This machine has no type, so I cannot compare it with past repairs. An administrator can set it on "
                        + "the equipment page.", List.of(), false, null);
                return;
            }
            String plain = plain(message);
            Boolean yes = yesOrNo(plain);
            List<Sign> signs = new ArrayList<>();
            if (pending != null && yes != null) {
                before.getView().getSymptoms().stream().map(DiagnosisService.SymptomRow::getSymptom)
                        .filter(s -> s.getId().equals(pending)).forEach(s -> signs.add(new Sign(s, yes, true)));
            } else {
                signs.addAll(signs(before.getView(), message, plain));
            }
            List<Sign> sure = signs.stream().filter(Sign::sure).toList();
            if (!sure.isEmpty()) {
                observe(chat, work, before, sure, userId, role);
                return;
            }
            Topic topic = Topic.of(plain);
            if (topic == Topic.GREETING || topic == Topic.THANKS || topic == Topic.CAUSE || topic == null) {
                if (!signs.isEmpty()) {
                    confirm(chat, before, signs.get(0).symptom);
                    return;
                }
            }
            if (topic == Topic.NOTHING && pending != null) {
                chat.doNotAskAgain(pending);
            }
            if (topic == null) {
                compare(chat, request, message, before, userId, role);
            } else {
                talk(chat, topic, work, before, firstName);
            }
        });
    }

    private void observe(AssistantChat chat, Intervention work, Advice before, List<Sign> sure, Long userId, RoleName role) {
        chat.keepAsDescription();
        String noted = sure.stream().map(s -> s.symptom.getName() + ": " + (s.present ? "yes" : "no"))
                .collect(Collectors.joining(", "));
        if (!before.getView().isCanObserve()) {
            Advice advice = assistant.advise(work.getMaintenanceRequest(), chat.described(), userId, role);
            reply(chat, "I understand: " + noted + ". Only " + work.getTechnician().getFullName()
                    + " can record it on this job, so my ranking does not change. " + opinion(advice), advice);
            return;
        }
        sure.forEach(s -> diagnosis.saveObservation(work.getMaintenanceRequest().getId(), s.symptom.getId(), s.present, userId));
        Db.em().flush();
        Advice after = assistant.advise(work.getMaintenanceRequest(), chat.described(), userId, role);
        String cause = causeOf(after);
        String change = cause != null && causeOf(before) != null && !cause.equals(causeOf(before)) ? "That changes my mind. " : "";
        reply(chat, "Noted. " + noted + ". " + change + opinion(after), after);
    }

    private void confirm(AssistantChat chat, Advice advice, Symptom symptom) {
        if (advice.getView().getSymptoms().stream().anyMatch(s -> s.getSymptom().getId().equals(symptom.getId())
                && "present".equals(s.getState()))) {
            reply(chat, "I already have " + quote(symptom.getName()) + ". " + opinion(advice), advice);
            return;
        }
        chat.keepAsDescription();
        boolean canAnswer = advice.getView().isCanObserve();
        chat.reply("Do you mean \"" + symptom.getName() + "\"?" + (canAnswer ? ""
                : " Only the technician of this job can record it."), List.of(), false, canAnswer ? symptom.getId() : null);
    }

    /** Nothing was recognised by name: look for a past problem described with the same words. */
    private void compare(AssistantChat chat, MaintenanceRequest request, String message, Advice before, Long userId,
                         RoleName role) {
        Memory memory = assistant.closest(before, message);
        if (memory != null) {
            chat.keepAsDescription();
            Advice advice = assistant.advise(request, chat.described(), userId, role);
            reply(chat, "That reminds me of a past repair: " + tell(memory) + " " + opinion(advice), advice);
            return;
        }
        Set<Long> useful = before.getUsualSymptomIds();
        List<String> known = before.getView().getSymptoms().stream().map(DiagnosisService.SymptomRow::getSymptom)
                .filter(s -> useful.contains(s.getId())).map(Symptom::getName).limit(6).toList();
        if (known.isEmpty()) {
            chat.reply("I did not understand that, and I have no past repair of this type of machine to compare with. Your "
                    + "explanation at the end will be my first lesson.", List.of(), false, null);
        } else {
            chat.reply("I did not understand that. I only know this machine and its past repairs. These are the signs I know. "
                    + "Do you see one of them?", known, false, null);
        }
    }

    private void talk(AssistantChat chat, Topic topic, Intervention work, Advice advice, String firstName) {
        Option first = advice.getOptions().isEmpty() ? null : advice.getOptions().get(0);
        switch (topic) {
            case GREETING -> reply(chat, "Hello " + firstName + ". " + opinion(advice), advice);
            case THANKS -> chat.reply("You are welcome. When it runs again, explain the repair below so that the next "
                    + "technician can use it.", List.of(), false, null);
            case HELP -> chat.reply("I compare this problem with the repairs already done here. You can:", List.of(
                    "describe what you see, hear or smell", "answer my checks with yes or no", "ask what to do",
                    "ask why I think so", "ask if it happened before", "tell me that a repair did not work"), false, null);
            case NOTHING -> reply(chat, advice.getQuestions().stream().allMatch(q -> chat.isUnknown(q.getSymptom().getId()))
                    ? "No problem. " + opinion(advice) + " Ask me what to do and I will tell you what I know."
                    : "No problem, let us check one thing at a time.", advice);
            case CAUSE -> reply(chat, opinion(advice), advice);
            case NOT_KNOWN -> chat.reply("The repair history does not say that, so I will not guess. I can tell you the steps, the "
                    + "reasons, or what happened before.", List.of(), false, null);
            case SAFETY -> chat.reply("Before you open the machine: stop it, lock out the power and release any pressure. Follow "
                    + "the safety rules of your workshop first. I only know past repairs.", List.of(), false, null);
            case WHY -> {
                if (first == null) {
                    reply(chat, opinion(advice), advice);
                } else {
                    List<String> reasons = new ArrayList<>(first.getReasons());
                    if (first.getFix() != null) {
                        reasons.add("\"" + first.getFix().getSolution().getTitle() + "\": " + record(first));
                    }
                    if (!advice.isFromSymptoms()) {
                        reasons.add("No sign was checked yet, so this is only a first idea");
                    }
                    chat.reply("I think of " + quote(first.getCause().getName()) + " because:", reasons, false, null);
                }
            }
            case HISTORY -> {
                if (advice.getMemories().isEmpty()) {
                    chat.reply("I found no similar problem in the past repairs.", List.of(), false, null);
                } else {
                    chat.reply("These past repairs look like this one:",
                            advice.getMemories().stream().map(AssistantDialogue::tell).toList(), false, null);
                }
            }
            case HOW -> steps(chat, work, first, "");
            case FAILED -> {
                if (advice.getOptions().size() > 1) {
                    Option next = advice.getOptions().get(1);
                    steps(chat, work, next, "Then look at the next possibility: " + quote(next.getCause().getName()) + ". ");
                } else {
                    reply(chat, "I have no other cause in the past repairs. Tell me what you see now. If you solve it "
                            + "yourself, explain it below and I will learn it.", advice);
                }
            }
            case DONE -> chat.reply(work.getStatus() == RequestStatus.ASSIGNED
                    ? "Good. Press \"Start work\" first, then explain the repair in \"How did you repair it?\" so that I can learn it."
                    : "Good. Test the machine, then fill in \"How did you repair it?\" below. I will use it for the next repair.",
                    List.of(), false, null);
        }
    }

    private void steps(AssistantChat chat, Intervention work, Option option, String start) {
        if (option == null || option.getFix() == null) {
            chat.reply(start + "I know no published repair for this yet. Describe what you see and I will compare again.",
                    List.of(), false, null);
            return;
        }
        chat.reply(start + "Try " + quote(option.getFix().getSolution().getTitle()) + " (" + record(option) + ")."
                + (option.getWarning() == null ? "" : " Careful: " + option.getWarning())
                + (work.getStatus() == RequestStatus.ASSIGNED ? " Press \"Start work\" before you begin." : ""),
                option.getSteps(), true, null);
    }

    private static String record(Option option) {
        long repairs = option.getFix().getRepairs();
        return repairs == 0 ? "no confirmed result yet"
                : "it fully solved " + option.getFix().getFull() + " of " + repairs + (repairs == 1 ? " repair" : " repairs");
    }

    private static String tell(Memory memory) {
        String repairs = memory.getAttempts().stream()
                .map(a -> a.getAttempt().getSolution().getTitle() + " (" + a.getState().toLowerCase(Locale.ROOT) + ")")
                .collect(Collectors.joining(", "));
        return quote(memory.getRequest().getTitle()) + " on "
                + (memory.isSameMachine() ? "this machine" : memory.getRequest().getEquipment().getName()) + ", "
                + memory.getRequest().getCreatedAt().toLocalDate() + ". Cause: " + memory.getCauses() + "."
                + (repairs.isEmpty() ? "" : " Repair: " + repairs + ".");
    }

    private static String opinion(Advice advice) {
        if (advice.getConfirmedCause() != null) {
            return "You confirmed the cause: " + quote(advice.getConfirmedCause().getName()) + ".";
        }
        if (advice.getOptions().isEmpty()) {
            return advice.getCaseCount() == 0
                    ? "I know no past repair of this type of machine yet. I will learn from the one you explain."
                    : "I found nothing similar in " + advice.getCaseCount() + " past repairs. Tell me what you see, hear or smell.";
        }
        Option first = advice.getOptions().get(0);
        return "Likely".equals(first.getConfidence()) ? "The most likely cause is " + quote(first.getCause().getName()) + "."
                : "My first idea is " + quote(first.getCause().getName()) + ", but I am not sure yet.";
    }

    private static String causeOf(Advice advice) {
        return advice.getOptions().isEmpty() ? null : advice.getOptions().get(0).getCause().getName();
    }

    /** Ends with the most useful check, when there is one left. */
    private static void reply(AssistantChat chat, String text, Advice advice) {
        Symptom next = advice.getQuestions().stream().map(RepairAssistant.Question::getSymptom)
                .filter(s -> !chat.isUnknown(s.getId())).findFirst().orElse(null);
        chat.reply(text + (next == null ? "" : " Please check: " + quote(next.getName()) + ". Is it the case?"), List.of(), false,
                next == null ? null : next.getId());
    }

    private static String quote(String name) {
        return "\"" + name + "\"";
    }

    /** Signs found in the message. Only what is clearly said is sure; the rest needs a yes or no. */
    private static List<Sign> signs(DiagnosisService.View view, String message, String plain) {
        List<Symptom> all = view.getSymptoms().stream().map(DiagnosisService.SymptomRow::getSymptom).toList();
        boolean asked = message.contains("?") || QUESTIONS.contains(plain.strip().split(" ")[0]);
        List<Sign> signs = new ArrayList<>();
        for (String part : message.split("[.,;!?]+|(?i:\\b(?:but|mais|ama)\\b)")) {
            Set<String> words = new HashSet<>(List.of(plain(part).strip().split(" ")));
            boolean negated = words.stream().anyMatch(NEGATIONS::contains);
            for (Symptom symptom : all) {
                double share = ProblemText.share(part, symptom.getName());
                boolean nameNegated = plain(symptom.getName()).contains(" not ");
                boolean rareWord = ProblemText.words(symptom.getName()).stream().anyMatch(w ->
                        ProblemText.words(part).stream().anyMatch(said -> ProblemText.alike(said, w))
                                && all.stream().filter(o -> ProblemText.words(o.getName()).contains(w)).count() == 1);
                if (share == 1 && !asked) {
                    signs.add(new Sign(symptom, negated == nameNegated, true));
                } else if (share > 0 && (share >= 0.6 || rareWord) && !asked && !negated) {
                    signs.add(new Sign(symptom, true, false));
                }
            }
        }
        signs.sort(java.util.Comparator.comparingDouble((Sign s) -> -ProblemText.share(message, s.symptom.getName())));
        return signs.stream().filter(Objects::nonNull).toList();
    }

    private static Boolean yesOrNo(String plain) {
        String[] words = plain.strip().split(" ");
        return words.length > 3 ? null : YES.contains(words[0]) ? Boolean.TRUE : NO.contains(words[0]) ? Boolean.FALSE : null;
    }

    /** Lower case, no accents, repeated letters once ("seee" and "see" are the same), a space on both sides. */
    static String plain(String text) {
        return " " + Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").replaceAll("(\\p{L})\\1+", "$1").strip() + " ";
    }
}
