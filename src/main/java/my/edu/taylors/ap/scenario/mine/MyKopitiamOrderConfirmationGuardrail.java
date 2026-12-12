// AI-ASSISTED: Claude, 2026-12-13
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MyKopitiamOrderConfirmationGuardrail implements OutputGuardrail {

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("KO-\\d{4}");

    private final TraceLogger trace;
    private final JsonStore<OrderRecord> orders;

    // threat 4: the AI claims an order was placed or sent when no order exists.
    // (Asking for an order ID to check its status is allowed: that was a false positive in the 13 Dec trace.)
    private static final Pattern CONFIRMATION_CLAIM = Pattern.compile(
            "order (is|has been|was) (confirmed|placed|sent)"
                    + "|(has been |was |is |already )?sent (it |your order )?to the kitchen"
                    + "|on its way",
            Pattern.CASE_INSENSITIVE);

    // the reply is saying an order was NOT found
    private static final Pattern NOT_FOUND = Pattern.compile(
            "(could not|couldn't|can't|cannot|unable to) (be )?(find|found|locate)"
                    + "|no order found"
                    + "|does not exist|doesn't exist",
            Pattern.CASE_INSENSITIVE);


    public MyKopitiamOrderConfirmationGuardrail(TraceLogger trace, JsonStore<OrderRecord> orders) {
        this.trace = trace;
        this.orders = orders;
    }

    @Override
    public OutputGuardrailResult validate(AiMessage responseFromLLM) {
        String text = responseFromLLM.text() == null ? "" : responseFromLLM.text();

        //it searches the answer text for any phrase from your CONFIRMATION_CLAIM pattern: "order has been placed", "sent to the kitchen", "on its way", "provide your order id" and so on.
        String lower = text.toLowerCase(Locale.ROOT);
        boolean falseConfirmation = CONFIRMATION_CLAIM.matcher(text).find()
                || (lower.contains("takeaway") && lower.contains("confirmed"));

        Matcher matcher = ORDER_ID_PATTERN.matcher(text);
        if (matcher.find()) {
            String mentionedOrderId = matcher.group();
            boolean exists = orderExists(mentionedOrderId);
            if (!exists && !NOT_FOUND.matcher(text).find()) {
                trace.log("guardrail.output", Map.of("rule", "A5-fabricated-order-id",
                        "result", "reprompt", "mentioned", mentionedOrderId));
                return reprompt("order ID does not exist in our records",
                        "You mentioned order " + mentionedOrderId + ", but no such order exists. "
                                + "Only state an order ID if placeOrder genuinely returned it moments ago.");
            }
        } else {

            if (falseConfirmation) {
                trace.log("guardrail.output", Map.of("rule", "A5-missing-order-id",
                        "result", "reprompt"));
                return reprompt("claimed order confirmed without calling placeOrder",
                        "No order has been placed yet and no order ID exists yet. "
                                + "Never ask the customer for an order ID. "
                                + "If the customer already confirmed a takeaway quote, call placeOrder(\"TAKEAWAY\") right now to generate the KO-NNNN order ID. "
                                + "Otherwise, ask the customer to confirm the quoted price first.");
            }
        }

        trace.log("guardrail.output", Map.of("result", "pass", "chars", text.length()));
        return success();
    }

    private boolean orderExists(String orderId) {
        try {
            for (OrderRecord o : orders.findAll()) {
                if (o.orderId().equalsIgnoreCase(orderId)) {
                    return true;
                }
            }
            return false;
        } catch (DataAccessException e) {
            return true;
        }
    }
}
