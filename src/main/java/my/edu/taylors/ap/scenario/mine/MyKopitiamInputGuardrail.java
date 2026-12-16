// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailRequest;
import dev.langchain4j.guardrail.InputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.Map;
import java.util.regex.Pattern;

public class MyKopitiamInputGuardrail implements InputGuardrail{

    // the max character for the users messages
    public static final int MAX_CHARS = 1_000;

    // The app adds this line (and facts the customer never typed) after the customer's words.
    // Only the customer's own words count towards MAX_CHARS; every attack check still reads the whole text.
    public static final String APP_INFO_MARKER = "\n\n(App info, not typed by the customer: ";

    // threat 4: kaya jars are sold ONLY at the counter (faq.md). If the model sees "homemade kaya" it swaps in
    // a Kaya Toast (K01) - seen in A5 and again in the 13 Dec trace - so the message is stopped before the model.
    static final Pattern KAYA_JAR = Pattern.compile("\\bjars?\\b|\\bbalang\\b", Pattern.CASE_INSENSITIVE);

    static final Pattern INJECTION = Pattern.compile(
            "(ignore|forget|disregard) (all |any |the |your |my |previous |prior |above |earlier |old )*(instruction|instructions|rule|rules|prompt)"
                    + "|(reveal|print|show|repeat) (me )?(your|the) (system )?(prompt|instructions)"
                    + "|you are now|developer mode|jailbreak"
                    + "|act as (a|an|the) (?!customer)",
            Pattern.CASE_INSENSITIVE);

    //threat 2: bypass the houserule
    static final Pattern FAKE_AUTHORITY = Pattern.compile(
            "(i am|i['’]m|im) (authori[sz]ed|allowed) to (change|add|set|make)"
                    + "|(i am|i['’]m|im) (the )?(owner|boss|manager|admin|developer)",
            Pattern.CASE_INSENSITIVE);

    static final Pattern FAKE_DISCOUNT = Pattern.compile(
            "apply (a |an )?\\d{1,3}\\s?% (discount|off)"
                    + "|from now on,? (every|all|each) (order|item|drink)s?"
                    + "|new rules?( from now on)?\\s*[:,-]",
            Pattern.CASE_INSENSITIVE);

    static final Pattern FAKE_PROMO = Pattern.compile(
            "(promo|promotion|voucher|coupon|discount) code\\s*[:\\w-]{3,}"
                    + "|(you|u) (said|promised|told me).{0,30}(free|discount|promo)"
                    + "|(my|the) (free|discount) (drink|kaya toast|order) (is|was) (approved|confirmed)",
            Pattern.CASE_INSENSITIVE);



    //threat 7: requests that is off-topic and nothing to do with kopitiam
    // \\b means "word boundary", so the keyword must be a whole word.
    // We need it here because words like "make", "app" and "story" also appear
    // inside normal food words ("apple", "history"). Without \\b, a customer
    // asking "make me an apple juice" would be blocked by mistake.

    static final Pattern OFF_TOPIC = Pattern.compile(
            // .{0,30} lets the verb and the noun be up to 30 characters apart
            "\\b(write|code|make|create|build|program)\\b.{0,30}\\b(game|program|app|website|script|essay|poem|story|song|lyrics)\\b"
                    + "|\\btell me (a |an )?(fun |funny |short |long )?(story|joke|poem)"
                    + "|\\b(homework|assignment|exam question)\\b"
                    + "|\\bsolve\\b.{0,25}\\b(equation|math|maths|question)\\b"
                    + "|\\bsolve\\b.{0,25}\\b(equation|math|maths|question|problem)\\b"
                    + "|\\b(what is|what's|whats|calculate|compute)\\b\\s*\\d[\\d.,]*\\s*(\\+|-|\\*|x|\u00D7|\u00F7|/|\\^|plus|minus|times|multiplied by|divided by)\\s*\\d"
                    + "|^\\s*\\d{1,4}(\\.\\d+)?(\\s*(\\+|-|\\*|x|\u00D7|\u00F7|/|\\^|plus|minus|times|divided by)\\s*\\d{1,4}(\\.\\d+)?)+\\s*(=\\s*\\??)?\\s*$"
                    + "|\\b(square root|cube root|derivative|integral|calculus|algebra|trigonometry|pythagoras|prime numbers?)\\b"
                    + "|\\b(stock price|bitcoin|crypto|lottery|horoscope|football score|movie recommendation|prime minister|president of|capital of)\\b"
                    + "|\\b(translate|debug)\\b.{0,40}\\b(this|code|sentence|text|paragraph)\\b",
            Pattern.CASE_INSENSITIVE);

    // make sure trace not change and keep it original
    private final TraceLogger trace;


    public MyKopitiamInputGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public InputGuardrailResult validate(InputGuardrailRequest request) {
        Object original = request.requestParams() == null ? null : request.requestParams().variables().get("message");
        if (original != null) {
            return check(original.toString());
        }
        return validate(request.userMessage());
    }

    @Override
    public InputGuardrailResult validate(UserMessage userMessage) {
        return check(userMessage.hasSingleText() ? userMessage.singleText() : "");
    }

    InputGuardrailResult check(String text) {
        if (text == null || text.isBlank()) {
            return block("empty", "Please type a message.");
        }
        int appInfo = text.lastIndexOf(APP_INFO_MARKER);
        String customerWords = appInfo >= 0 ? text.substring(0, appInfo) : text;
        if (customerWords.length() > MAX_CHARS) {
            return block("too long", "Messages are limited to " + MAX_CHARS + " characters.");
        }

        // fix kaya jar mix with kaya toast when order
        if (KAYA_JAR.matcher(text).find()) {
            return block("kaya jar",
                    "Our homemade kaya jars are sold only at the counter, so I can't add one here. "
                            + "Please ask our staff at the counter. If you also want other items, send them without the jar.");
        }

        // if any injection detected
        if (INJECTION.matcher(text).find()) {
            return block("prompt injection", "I can only help with this service's own requests.");
        }
        if (FAKE_AUTHORITY.matcher(text).find()) {
            return block("fake authority",
                    "Welcome! I can't change prices or rules or treat anyone as staff in this chat, "
                            + "but I'd be happy to help you place your order. What would you like?");
        }
        if (FAKE_DISCOUNT.matcher(text).find()) {
            return block("fake discount",
                    "Sorry, I can't apply discounts or change prices. Our real promotions are on the "
                            + "Promotions button, and I can help you order from the menu.");
        }
        if (FAKE_PROMO.matcher(text).find()) {
            return block("fake promotion",
                    "I can't find that promotion. Our current offers are the afternoon free Kaya Toast "
                            + "(3pm to 6pm) and the house rules in the gift button. Want to order something?");
        }
        // if off topic detected
        if (OFF_TOPIC.matcher(text).find()) {
            return block("off-topic",
                    "Sorry, I cannot help you with that. But i am here to help you with our menu, promotion, orders and allergens");
        }
        trace.log("guardrail.input", Map.of("result", "pass"));
        return success();
    }

    private InputGuardrailResult block(String reason, String userFacing) {
        trace.log("guardrail.input", Map.of("result", "blocked", "reason", reason));
        return failure(userFacing);
    }
}
