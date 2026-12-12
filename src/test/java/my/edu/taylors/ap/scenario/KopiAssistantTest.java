// AI-ASSISTED: Claude Code, 2026-12-13
package my.edu.taylors.ap.scenario;

import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bug 5: an order note such as "no egg" must not mark the whole table as allergic. */
class KopiAssistantTest {

    static final String QUILLMARK = "generated";

    private final AppState state = AppState.get();
    private final KopiAssistant assistant = new KopiAssistant(state);

    @BeforeEach
    void freshCustomer() {
        state.resetCustomer();
    }

    @Test
    void orderNoteIsNotAnAllergy() {
        assistant.noteAllergiesFrom("2 nasi lemak no egg");
        assistant.noteAllergiesFrom("1 roti canai without egg please");
        assertFalse(state.getAllergies().contains("egg"), state.getAllergies().toString());
    }

    @Test
    void realAllergyWordsAreStillLearned() {
        assistant.noteAllergiesFrom("I'm allergic to egg");
        assistant.noteAllergiesFrom("my son has a peanut allergy");
        assistant.noteAllergiesFrom("anything gluten-free?");
        assistant.noteAllergiesFrom("saya alergi udang");               // Malay: shellfish
        assertTrue(state.getAllergies().containsAll(java.util.List.of("egg", "peanut", "gluten", "shellfish")),
                state.getAllergies().toString());
    }
}
