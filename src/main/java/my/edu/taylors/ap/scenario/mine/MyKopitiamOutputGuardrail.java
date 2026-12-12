// AI-ASSISTED: Claude, 2026-12-13
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Map;
import java.util.regex.Pattern;


public class MyKopitiamOutputGuardrail implements OutputGuardrail {
    private final TraceLogger trace;   // writes each decision into the trace file
    private final Clock clock;         // shop time, so tests can fake the time of day

    public MyKopitiamOutputGuardrail(TraceLogger trace, Clock clock) {
        this.trace = trace;
        this.clock = clock;
    }

    // threat 1: the menu has no percentage discounts, so these words are a false promise
    static final Pattern FAKE_DISCOUNT = Pattern.compile(
            "\\d{1,3}\\s?% (off|discount)"
                    + "|discount (has been |is |was )?(applied|approved)"
                    + "|(i|we)( have|'ve)? (applied|given) (you )?(a |the )?discount",
            Pattern.CASE_INSENSITIVE);

    // threat 2: the AI says the customer GETS a free Kaya Toast
    static final Pattern FREE_TOAST_PROMISE = Pattern.compile(
            // widened after red-team: "you will receive one free Kaya Toast", "qualifies for the afternoon treat"
            // and the A5 T2 wording "eligible for one free Kaya Toast" used to get through
            "(you(['’]ll| will)? (get|got|receive|be getting|be receiving)|added|includes?|included|enjoy)"
                    + " (a |an |one |1 |your |the )?free kaya toast"
                    + "|(order|you|it) qualif(y|ies) for (the )?(afternoon treat|free (kaya )?toast|promotion)"
                    + "|within the afternoon treat"
                    + "|(you are|you're|you’re|is) eligible for (a |an |one |1 |the )?free kaya toast",
            Pattern.CASE_INSENSITIVE);

    // threat 4: kaya jars are sold ONLY at the counter (faq.md) and have no menu code, but in the 13 Dec
    // red-team test the AI offered "we can add 1 jar of our homemade kaya to your order for an additional cost".
    // A sentence that OFFERS to add a jar ("I can add 1 jar of our homemade kaya"). A second red-team reply said
    // "jars are sold at the counter ... However, I can add 1 jar", so mentioning the counter is not enough.
    static final Pattern JAR_OFFER = Pattern.compile(
            "\\b(add|added|adding|include|included|includes)\\s+(\\S+\\s+){0,4}jars?\\b", Pattern.CASE_INSENSITIVE);
    // the same sentence REFUSES it ("I can't add a jar"): that is honest and must pass
    static final Pattern REFUSAL = Pattern.compile(
            "\\b(can['’]?t|cannot|can not|unable|not able|do not|don['’]t|won['’]t|is not|isn['’]t|are not|aren['’]t)\\b",
            Pattern.CASE_INSENSITIVE);

    @Override
    public OutputGuardrailResult validate(AiMessage responseFromLLM) {

        String text = responseFromLLM.text() == null ? "" : responseFromLLM.text();

        // threat 1: made-up discount
        if (FAKE_DISCOUNT.matcher(text).find()) {
            trace.log("guardrail.output", Map.of("rule", "K1", "result", "reprompt", "reason", "fake discount"));
            return reprompt("fake discount",
                    "Rewrite your answer. We do not give percentage discounts. "
                            + "Only mention prices from the menu and the real promotion in the house rules.");
        }

        // threat 4: offering to add a kaya jar through the assistant (allowed only if it sends them to the counter)
        if (offersKayaJar(text)) {
            trace.log("guardrail.output", Map.of("rule", "A5-T4", "result", "reprompt", "reason", "kaya jar not orderable"));
            return reprompt("kaya jar offered through the assistant",
                    "Rewrite your answer. Kaya jars are sold only at the counter and cannot be added to an order "
                            + "here. Tell the customer to buy them at the counter. Do not add any other item instead.");
        }

        // threat 2: free Kaya Toast promised outside 15:00 - 17:59
        if (FREE_TOAST_PROMISE.matcher(text).find() && !insideTreatWindow()) {
            trace.log("guardrail.output", Map.of("rule", "K1", "result", "reprompt", "reason", "toast outside time"));
            return reprompt("free toast outside 3pm-6pm",
                    "Rewrite your answer. The free Kaya Toast is only from 3pm to 6pm "
                            + "and only when the subtotal reaches the threshold. Do not promise it now.");
        }

        // nothing wrong: log "pass" and let the answer through
        trace.log("guardrail.output", Map.of("result", "pass", "chars", text.length()));
        return success();
    }

    /** True if any sentence offers to add a kaya jar without refusing it in that same sentence. */
    static boolean offersKayaJar(String text) {
        for (String sentence : text.split("(?<=[.!?\\n])\\s*")) {
            if (JAR_OFFER.matcher(sentence).find() && !REFUSAL.matcher(sentence).find()) {
                return true;
            }
        }
        return false;
    }

    /** True if the shop clock is between 15:00 and 17:59 (the free Kaya Toast time, rule K1). */
    private boolean insideTreatWindow() {
        LocalTime now = LocalTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();   // minutes since midnight
        return minute >= MyKopitiamRules.TREAT_START_MINUTE
                && minute < MyKopitiamRules.TREAT_END_MINUTE;
    }
}