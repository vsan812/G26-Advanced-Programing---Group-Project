package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tools the kopitiam agent may call. Each method is small: it validates input, delegates to
 * {@link MyKopitiamService} and returns plain text the model can relay.
 */
public class MyKopitiamTools {

    private final MyKopitiamService service;
    private final JsonStore<OrderRecord> orders;
    private final JsonStore<StoredQuote> quotes;
    private final Clock clock;

    public MyKopitiamTools(MyKopitiamService service, JsonStore<OrderRecord> orders,
                           JsonStore<StoredQuote> quotes, Clock clock) {
        this.service = service;
        this.orders = orders;
        this.quotes = quotes;
        this.clock = clock;
    }
    //TODO Yi EN SearchMenu
    public String searchMenu(@P("a keyword to search for, an exact item code like D01, a category (DRINK, FOOD, SNACK), or an empty string to list everything") String keyword) {
        List<MenuItem> hits = service.search(keyword);
        return null;
    }

    //TODO YI EN getAllergens
    public String getAllergens(@P("the exact menu item code, e.g. F01 for Nasi Lemak Biasa") String itemCode)
            throws RuleViolationException {
        MenuItem item = service.find(itemCode);
        return null;
    }

    //TODO VY SAN quoteOrder
    public String quoteOrder(@ToolMemoryId String chatSessionId,
                             @P("the items the customer wants, written as CODExQUANTITY pairs separated by commas, e.g. D01x2,F03x1") String items,
                             @P("true if the customer is eating in the shop, false if this is a takeaway order") boolean dineIn)
            throws RuleViolationException, DataAccessException {
        Quote q = service.quote(MyKopitiamService.parseItems(items), dineIn);
        return null;

    }

    //TODO VY SAN placeOrder
    public String placeOrder(@ToolMemoryId String chatSessionId,
                             @P("table number (e.g. \"12\") for dine-in, or \"TAKEAWAY\" for takeaway") String tableNumber)
            throws RuleViolationException, DataAccessException {
       return null;
    }

    @Tool("Explain the current afternoon-treat promotion and whether the customer's order qualifies. "
            + "Always call this tool whenever the customer asks about promotions, deals, discounts, offers, or free items; "
            + "never answer such questions from memory or general knowledge.")
    public String explainPromotion(@P("items as CODExQTY separated by commas, e.g. D01x2,F03x1; leave empty if just asking in general") String items)
            throws RuleViolationException {
        long subtotal = 0;
        if (items != null && !items.isBlank()) {
            subtotal = service.calculateSubtotalOnly(MyKopitiamService.parseItems(items));
        }
        return service.describePromotionStatus(subtotal);
    }

    @Tool("Check the status of a previously placed order by its order ID.")
    public String checkOrderStatus(@P("order ID, e.g. KO-0001") String orderId) throws DataAccessException {
        OrderRecord found = findOrder(orderId);
        if (found == null) {
            return "No order found with ID " + orderId + ". Please check the order ID and try again.";
        }

        long minutesAgo = minutesSince(found.orderTime());

        StringBuilder sb = new StringBuilder();
        sb.append("Order ").append(found.orderId()).append(": status is ").append(found.status()).append(".\n");
        sb.append("Placed ").append(minutesAgo).append(" minute(s) ago.\n");
        if (minutesAgo > 15) {
            sb.append("This is taking longer than usual - please check with our counter staff.");
        }
        return sb.toString();
    }

    private OrderRecord findOrder(String orderId) throws DataAccessException {
        for (OrderRecord o : orders.findAll()) {
            if (o.orderId().equalsIgnoreCase(orderId)) {
                return o;
            }
        }
        return null;
    }

    private long minutesSince(String isoTimestamp) {
        Instant then = Instant.parse(isoTimestamp);
        Instant now = Instant.now(clock);
        return Duration.between(then, now).toMinutes();
    }
}