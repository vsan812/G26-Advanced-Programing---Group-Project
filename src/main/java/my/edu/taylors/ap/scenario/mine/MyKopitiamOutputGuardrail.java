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
            "(you (get|got|will get|receive)|added|includes?|included|enjoy) (a |your |the )?free kaya toast",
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

    /** True if the shop clock is between 15:00 and 17:59 (the free Kaya Toast time, rule K1). */
    private boolean insideTreatWindow() {
        LocalTime now = LocalTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();   // minutes since midnight
        return minute >= MyKopitiamRules.TREAT_START_MINUTE
                && minute < MyKopitiamRules.TREAT_END_MINUTE;
    }
}