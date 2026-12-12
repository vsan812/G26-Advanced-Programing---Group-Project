// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import dev.langchain4j.guardrail.InputGuardrailException;
import dev.langchain4j.guardrail.OutputGuardrailException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

/** Turns an error from the real agent into a short sentence a customer can understand. */
public final class AiErrors {

    static final String QUILLMARK = "generated";

    private AiErrors() {
    }

    public static String forCustomer(Throwable error) {
        if (error instanceof InputGuardrailException) {
            // show the guardrail's own friendly text (e.g. the kaya jar or fake-authority message)
            String m = error.getMessage() == null ? "" : error.getMessage();
            int i = m.indexOf("with this message:");
            if (i >= 0 && !m.substring(i + "with this message:".length()).isBlank()) {
                return m.substring(i + "with this message:".length()).trim();
            }
            return "Sorry, I can't help with that message. Please rephrase it.";
        }
        if (error instanceof OutputGuardrailException) {
            return "Sorry, I couldn't give a safe answer to that. Please rephrase, or ask our staff.";
        }
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof MyKopitiamExceptions.InputBlockedException blocked) {
                return blocked.customerMessage();  // the guardrail's own friendly sentence (Extract order)
            }
            if (t instanceof RuleViolationException rv) {
                return "House rule " + rv.ruleId() + ": " + rv.getMessage();
            }
            if (t instanceof ConnectException) {
                return "I can't reach my AI brain right now (is Ollama running?). Please ask our staff, or try again.";
            }
            if (t instanceof HttpTimeoutException) {
                return "I'm taking too long to answer. Please try again in a moment.";
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return "Sorry, something went wrong on my side. Please try again.";
    }
}
