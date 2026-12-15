// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude Code, 2026-12-13
package my.edu.taylors.ap.scenario;

import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    // ---- "Kaya on the side": a free kitchen note, never a new item or a jar (threat 4 unchanged) ----

    @Test
    void kayaSideChipIsOfferedOnlyForTheBreadDishes() {
        var kayaToast = state.findById("kaya-toast").orElseThrow();
        var tehTarik = state.findById("teh-tarik").orElseThrow();
        assertTrue(state.addToCart(kayaToast, 1));
        assertTrue(assistant.itemAdded(kayaToast).quickReplies().contains(KopiAssistant.KAYA_SIDE));
        assertTrue(state.addToCart(tehTarik, 1));
        assertFalse(assistant.itemAdded(tehTarik).quickReplies().contains(KopiAssistant.KAYA_SIDE));
        assertFalse(assistant.isNoteChip(KopiAssistant.KAYA_SIDE), "not a chip for a drink");
    }

    @Test
    void kayaSideChipBecomesANoteOnThatLineAndAddsNothing() {
        var kayaToast = state.findById("kaya-toast").orElseThrow();
        assertTrue(state.addToCart(kayaToast, 1));
        assistant.itemAdded(kayaToast);
        assertTrue(assistant.isNoteChip(KopiAssistant.KAYA_SIDE), "handled by the app, not sent to the AI");

        assistant.reply(KopiAssistant.KAYA_SIDE);

        assertEquals(1, state.cartLines().size(), "no extra item is added");
        assertEquals(1, state.cartCount());
        assertEquals(KopiAssistant.KAYA_SIDE, state.cartLines().get(0).note());
        assertFalse(KopiAssistant.KAYA_SIDE.toLowerCase().matches(".*\\b(jars?|balang)\\b.*"),
                "the chip must never trip the kaya-jar guardrail");
    }
}
