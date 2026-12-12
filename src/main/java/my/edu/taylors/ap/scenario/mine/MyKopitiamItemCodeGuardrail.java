// AI-ASSISTED: Claude, 2026-12-13
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.UnknownMenuItemException;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks that every "Name (CODE)" in a reply uses the real code for that item.
 * B7 failure (trace-2026-12-12 seq 205): the AI wrote "Milo Ais (item D02)", but Milo Ais is D03.
 */
public class MyKopitiamItemCodeGuardrail implements OutputGuardrail {

    static final String QUILLMARK = "generated";


    // a code in brackets, e.g. "(F04)" or "(item D02)"
    static final Pattern CODE_IN_BRACKETS = Pattern.compile("\\(\\s*(?:item\\s+)?([A-Za-z]\\d{2})\\s*\\)");

    // how far back (characters) we look for the item name written before the code
    private static final int LOOK_BACK = 40;

    private final TraceLogger trace;
    private final MyKopitiamService service;   // the real menu (menu.json)

    public MyKopitiamItemCodeGuardrail(TraceLogger trace, MyKopitiamService service) {
        this.trace = trace;
        this.service = service;
    }

    @Override
    public OutputGuardrailResult validate(AiMessage responseFromLLM) {
        String text = responseFromLLM.text() == null ? "" : responseFromLLM.text();
        List<String> wrong = wrongCodes(text);

        if (!wrong.isEmpty()) {
            trace.log("guardrail.output", Map.of("rule", "A5-wrong-item-code", "result", "reprompt",
                    "wrong", String.join("; ", wrong)));
            return reprompt("item code does not match the item name",
                    "Some item codes in your answer are wrong: " + String.join("; ", wrong) + ". "
                            + "Never guess a code. Use the code given in the App info or call searchMenu, "
                            + "then rewrite your answer with the correct codes. Keep everything else in your answer, "
                            + "including any allergy warning and the advice to confirm with our staff.");
        }

        trace.log("guardrail.output", Map.of("result", "pass", "chars", text.length()));
        return success();
    }

    /** Every code in brackets whose real menu name is not written just before it. */
    public List<String> wrongCodes(String text) {
        List<String> wrong = new ArrayList<>();
        Matcher m = CODE_IN_BRACKETS.matcher(text);
        while (m.find()) {
            String code = m.group(1).toUpperCase(Locale.ROOT);
            String realName;
            try {
                realName = service.find(code).name();
            } catch (UnknownMenuItemException e) {
                wrong.add(code + " is not on our menu");
                continue;
            }
            // "Half-boiled Eggs (2)" is written as "Half-boiled Eggs", so drop the bracket part of the name
            String core = realName.replaceAll("\\s*\\(.*\\)", "").toLowerCase(Locale.ROOT);
            String before = textBefore(text, m.start()).toLowerCase(Locale.ROOT);
            if (!before.contains(core)) {
                // also tell the model the RIGHT code (13 Dec trace: it guessed F02, then F03, then ran out of retries)
                MenuItem meant = itemNamedIn(before);
                wrong.add(code + " is " + realName
                        + (meant == null ? "" : "; " + meant.name() + " is " + meant.code()));
            }
        }
        return wrong;
    }

    /** The menu item whose name is written in this text (the longest name wins), or null. */
    private MenuItem itemNamedIn(String text) {
        MenuItem best = null;
        int bestLength = 0;
        for (MenuItem item : service.menu()) {
            String core = item.name().replaceAll("\\s*\\(.*\\)", "").toLowerCase(Locale.ROOT);
            if (text.contains(core) && core.length() > bestLength) {
                best = item;
                bestLength = core.length();
            }
        }
        return best;
    }

    /** The words just before the code, stopping at the start of the line or list item. */
    private static String textBefore(String text, int codeStart) {
        String segment = text.substring(Math.max(0, codeStart - LOOK_BACK), codeStart);
        int cut = Math.max(segment.lastIndexOf('\n'), Math.max(segment.lastIndexOf(','), segment.lastIndexOf(';')));
        return cut >= 0 ? segment.substring(cut + 1) : segment;
    }
}