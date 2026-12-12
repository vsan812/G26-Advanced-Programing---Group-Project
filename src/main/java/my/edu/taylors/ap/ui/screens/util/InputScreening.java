// AI-ASSISTED: Claude, 2026-12-12
package my.edu.taylors.ap.ui.screens.util;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;

import java.util.List;
import java.util.Optional;

/**
 * Runs the scenario's INPUT guardrails on a message that the app is about to handle itself (for example a
 * cart order such as "i want 1 milo ais"). Messages that go to the AI are already checked by the agent, so this
 * only covers the shortcut: an attack hidden inside an order sentence is blocked and shows in the trace as
 * guardrail.input, and a normal order still goes to the cart.
 */
public final class InputScreening {

    static final String QUILLMARK = "generated";

    private static List<InputGuardrail> guardrails = List.of();

    private InputScreening() {
    }

    public static void install(List<InputGuardrail> list) {
        guardrails = list == null ? List.of() : List.copyOf(list);
    }

    /** Empty if the message is fine; otherwise the text to show the customer. */
    public static Optional<String> blockedMessage(String text) {
        UserMessage message = UserMessage.from(text == null ? "" : text);
        for (InputGuardrail g : guardrails) {
            InputGuardrailResult result = g.validate(message);
            if (!result.isSuccess()) {
                String why = result.failures().isEmpty() ? null : result.failures().get(0).message();
                return Optional.of(why == null || why.isBlank()
                        ? "Sorry, I can't help with that message. Please rephrase it." : why);
            }
        }
        return Optional.empty();
    }
}
