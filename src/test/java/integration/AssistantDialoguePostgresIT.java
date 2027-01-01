package integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import enums.ImmediateResult;
import enums.RoleName;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import service.AssistantChat;
import service.AssistantDialogue;
import service.DiagnosisService;
import service.InterventionService;
import service.RepairReport;
import service.SolutionService;
import util.Lang;

/** The conversation with the technician: what is understood, what is recorded and what is never invented. */
class AssistantDialoguePostgresIT {
    private final AssistantDialogue dialogue = new AssistantDialogue();
    private final InterventionService interventions = new InterventionService();
    private final AssistantChat chat = new AssistantChat();
    private Long manager;
    private Long technician;
    private Long employee;
    private Long machine;
    private Long request;
    private Long work;
    private Long rattle;
    private Long spark;
    private String cause;

    @BeforeEach
    void oneSolvedCase() throws SQLException {
        manager = TestDatabase.user("MANAGER");
        technician = TestDatabase.user("TECHNICIAN");
        employee = TestDatabase.user("EMPLOYEE");
        machine = TestDatabase.equipment("OPERATIONAL", TestDatabase.equipmentType(14));
        rattle = symptom("Flywheel rattling");
        spark = symptom("Sparks inside the cabinet");
        cause = "Loose flywheel " + machine;
        Long past = TestDatabase.request(machine, employee, "APPROVED", "MEDIUM");
        TestDatabase.update("UPDATE maintenance_requests SET title = 'Rattling press', description = 'Vibrates' WHERE id = ?", past);
        Long pastWork = TestDatabase.intervention(past, technician, manager, "IN_PROGRESS");
        new DiagnosisService().saveObservation(past, rattle, true, technician);
        new DiagnosisService().saveObservation(past, spark, true, technician);
        interventions.finish(pastWork, new RepairReport(null, cause, "Tighten the flywheel", "Stop the press\nTighten the bolts",
                ImmediateResult.FULL, "Ran for one hour"), technician);
        Long solution = TestDatabase.value("SELECT solution_id FROM repair_attempts WHERE intervention_id = ?", pastWork);
        new SolutionService().publish(solution, manager, RoleName.MANAGER);

        request = TestDatabase.request(machine, employee, "APPROVED", "MEDIUM");
        TestDatabase.update("UPDATE maintenance_requests SET title = 'hhbbh', description = 'hbhhhh' WHERE id = ?", request);
        work = TestDatabase.intervention(request, technician, manager, "IN_PROGRESS");
    }

    private static Long symptom(String name) throws SQLException {
        return TestDatabase.value("INSERT INTO symptoms(name, phenomenon) VALUES (?, ?) "
                + "ON CONFLICT (name) DO UPDATE SET phenomenon = excluded.phenomenon RETURNING id", name, name);
    }

    private AssistantChat.Line say(String message) {
        dialogue.answer(chat, interventions.get(work, technician, RoleName.TECHNICIAN), message, "Sami", technician,
                RoleName.TECHNICIAN);
        List<AssistantChat.Line> lines = chat.getLines();
        assertEquals(message.strip(), lines.get(lines.size() - 2).getText());
        assertFalse(lines.get(lines.size() - 1).isMine(), "every message gets an answer");
        return lines.get(lines.size() - 1);
    }

    private Boolean recorded(Long symptom) throws SQLException {
        return TestDatabase.value("SELECT present FROM symptom_observations WHERE maintenance_request_id = ? AND symptom_id = ?",
                request, symptom);
    }

    @Test
    void smallTalkIsAnsweredWithoutInventingARepair() throws SQLException {
        assertTrue(say("hello ").getText().startsWith("Hello Sami."));
        assertTrue(say("i seee nothing ").getText().startsWith("No problem."));
        AssistantChat.Line unknown = say("qwzx");
        assertTrue(unknown.getText().startsWith("I did not understand that."));
        assertTrue(unknown.getItems().contains("Flywheel rattling"));
        assertTrue(say("how much does it cost").getText().contains("I will not guess"));
        assertEquals("", chat.described(), "small talk is not a description of the problem");
        assertNull(recorded(rattle));
        assertThrows(IllegalArgumentException.class, () -> say("  "));
    }

    @Test
    void aDescribedSignIsRecordedAndLeadsToTheRepair() throws SQLException {
        AssistantChat.Line noted = say("the flywheel is ratling");
        assertEquals(Boolean.TRUE, recorded(rattle), "one typing mistake is accepted");
        assertTrue(noted.getText().contains(cause));
        AssistantChat.Line steps = say("kifeh nsala7ha");
        assertTrue(steps.getText().contains("Tighten the flywheel"));
        assertEquals(List.of("Stop the press", "Tighten the bolts"), steps.getItems());
        assertTrue(steps.isNumbered());
        assertFalse(say("why?").getItems().isEmpty());
        assertTrue(say("did it happen before?").getItems().get(0).contains("Rattling press"));
        assertTrue(say("it did not work").getText().contains("no other cause"));
        assertTrue(say("it still does not work").getText().contains("no other cause"));
        assertTrue(say("i fixed it").getText().contains("How did you repair it?"));
    }

    @Test
    void yesAndNoAnswerTheLastCheck() throws SQLException {
        AssistantChat.Line question = say("there are sparks");
        assertEquals(spark, question.getAskedSymptomId(), "half of a sign is confirmed first");
        assertNull(recorded(spark));
        say("oui");
        assertEquals(Boolean.TRUE, recorded(spark));
        AssistantChat.Line next = chat.getLines().get(chat.getLines().size() - 1);
        assertEquals(rattle, next.getAskedSymptomId());
        assertTrue(say("sparks").getText().startsWith("I already have"));
        AssistantChat.Line skipped = say("I don't know");
        assertNull(skipped.getAskedSymptomId(), "the same check is not asked twice");
        assertNull(recorded(rattle));
        say("no flywheel rattling");
        assertEquals(Boolean.FALSE, recorded(rattle));
    }

    @Test
    void aManagerCanAskButDoesNotRecord() throws SQLException {
        dialogue.answer(chat, interventions.get(work, manager, RoleName.MANAGER), "flywheel rattling", "Mona", manager,
                RoleName.MANAGER);
        assertNull(recorded(rattle));
        AssistantChat.Line answer = chat.getLines().get(1);
        assertNotNull(answer);
        assertTrue(answer.getText().contains("can record it on this job"));
        assertNull(answer.getAskedSymptomId());
    }

    @Test
    void speaksFrenchWithAFrenchReader() throws SQLException {
        Lang.use(Lang.FRENCH);
        try {
            Long noise = symptom("Grinding noise");
            assertTrue(say("Bonjour").getText().startsWith("Bonjour Sami."));
            assertTrue(say("Bruit de grincement").getText().contains("Bruit de grincement : oui"
                    .replace(" :", "\u00a0:")));
            assertEquals(true, recorded(noise));
            say("flywheel rattling");
            for (String button : List.of("Que dois-je faire ?", "Pourquoi ?", "C\u2019est déjà arrivé ?",
                    "Ça n\u2019a pas marché", "Je ne sais pas")) {
                assertFalse(say(button).getText().startsWith("Je n\u2019ai pas compris"), button);
            }
        } finally {
            Lang.reset();
        }
    }
}
