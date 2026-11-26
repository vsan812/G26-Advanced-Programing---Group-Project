package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamService;
import my.edu.taylors.ap.scenario.mine.MenuItem;
import my.edu.taylors.ap.scenario.mine.Quote;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.time.Duration;

/**
 * Tools the kopitiam agent may call. Each method is small: it validates input, delegates to
 * {@link MyKopitiamService} and returns plain text the model can relay.
 * Tool descriptions matter: the model decides which tool to call from them.
 */
public class MyKopitiamTools {

    /** Persisted order (runtime/orders.json). */
    public record QuoteOrder(String orderId, String customerName, String items, boolean dineIn,
                              long totalSen, String placedAt) { }

    private final MyKopitiamService service;
    private final JsonStore<OrderRecord> orders;
    private final Clock clock;

    public MyKopitiamTools(MyKopitiamService service, JsonStore<OrderRecord> orders, Clock clock) {
        this.service = service;
        this.orders = orders;
        this.clock = clock;
    }
    //TODO YI EN
    @Tool("Search the menu by keyword, item code or category (DRINK, FOOD, SNACK). Returns codes, names and prices.")
    public String searchMenu(@P("keyword, code or category; empty string lists everything") String keyword) {
        List<MenuItem> hits = service.search(keyword);
        if (hits.isEmpty()) {
            return "No menu items match '" + keyword + "'.";
        }
        return hits.stream()
                .map(m -> m.code() + " " + m.name() + " " + Money.rm(m.priceSen()) + (m.available() ? "" : " [SOLD OUT]"))
                .collect(Collectors.joining("\n"));
    }
    //TODO YI EN
    @Tool("Get the allergens recorded for one menu item. Always use this before answering any allergy question.")
    public String getAllergens(@P("menu item code, e.g. F01") String itemCode) throws RuleViolationException {
        MenuItem item = service.find(itemCode);
        String list = item.allergens().isEmpty() ? "none recorded in our data" : String.join(", ", item.allergens());
        return item.name() + ": allergens " + list + ". Data may be incomplete - customers must confirm with staff.";
    }
    //TODO VY SAN
    @Tool("Price an order without placing it. Applies all house rules (promotions, limits, charges, rounding).")
    public String quoteOrder(@P("items as CODExQTY separated by commas, e.g. D01x2,F03x1") String items,
                             @P("true for dine-in, false for takeaway") boolean dineIn) throws RuleViolationException {
        return service.quote(MyKopitiamService.parseItems(items), dineIn).describe();
    }
    //TODO VY SAN
    @Tool("Place an order after the customer has confirmed the quote. Returns the order ID.")
    public String placeOrder(@P("items as CODExQTY separated by commas, e.g. D01x2,F03x1") String items,
                             @P("true for dine-in, false for takeaway") boolean dineIn,
                             @P("customer's first name") String customerName)
            throws RuleViolationException, DataAccessException {
        Quote q = service.quote(MyKopitiamService.parseItems(items), dineIn);
        List<OrderRecord> all = orders.findAll();
        String id = String.format("KO-%04d", all.size() + 1);
        return "Order " + id + " placed. Total " + Money.rm(q.totalSen()) + ".";
    }

    //K1 - explain the afternoon-treat promotion; report eligibility + how much more is needed.
    @Tool("Explain the current afternoon-treat promotion and whether the customer's order qualifies. "
            + "Always call this tool whenever the customer asks about promotions, deals, discounts, offers, or free items "
            + "never answer such questions from memory or general knowledge.")
    public String explainPromotion(@P("items as CODExQTY separated by commas, e.g. D01x2,F03x1; leave empty if just asking in general") String items)
            throws RuleViolationException {
        long subtotal = 0;
        if (items != null && !items.isBlank()) {
            List<OrderRequest.OrderLine> requested = MyKopitiamService.parseItems(items);
            subtotal = service.calculateSubtotalOnly(requested);
        }
        return service.describePromotionStatus(subtotal);
    }

    //look up a placed order by ID, report its status + elapsed time since order was placed.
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
        List<OrderRecord> all = orders.findAll();
        for (OrderRecord o : all) {
            if (o.orderId().equalsIgnoreCase(orderId)) {
                return o;
            }
        }
        return null;
    }

    private long minutesSince(String orderTimeIso) {
        Instant placed = Instant.parse(orderTimeIso);
        Instant now = Instant.now(clock);
        return Duration.between(placed, now).toMinutes();
    }
}