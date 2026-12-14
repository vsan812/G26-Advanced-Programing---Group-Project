package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.ui.screens.state.AppState;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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
    /** Quotes whose K1 "almost a free toast" reminder was already shown. */
    private final Set<String> remindedQuotes = ConcurrentHashMap.newKeySet();

    public MyKopitiamTools(MyKopitiamService service, JsonStore<OrderRecord> orders,
                           JsonStore<StoredQuote> quotes, Clock clock) {
        this.service = service;
        this.orders = orders;
        this.quotes = quotes;
        this.clock = clock;
    }

    @Tool("Search the kopitiam menu by keyword, exact item code, or category (DRINK, FOOD, or SNACK). "
            + "Use an empty keyword to list the entire menu. Returns each match's code, name, price, "
            + "and whether it is sold out.")
    public String searchMenu(@P("a keyword to search for, an exact item code like D01, a category (DRINK, FOOD, SNACK), or an empty string to list everything") String keyword) {
        List<MenuItem> hits = service.search(keyword);
        if (hits.isEmpty()) {
            return "No menu items match '" + keyword + "'.";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            MenuItem m = hits.get(i);
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(m.code()).append(" ");
            sb.append(m.name()).append(" ");
            sb.append(Money.rm(m.priceSen()));
            if (!m.available()) {
                sb.append(" [SOLD OUT]");
            }
        }
        return sb.toString();
    }

    @Tool("Look up the allergens recorded for one specific menu item by its exact code. "
            + "Always call this tool before answering any question about allergies, ingredients, "
            + "or whether a dish is safe to eat. Never answer allergy questions from memory.")
    public String getAllergens(@P("the exact menu item code, e.g. F01 for Nasi Lemak Biasa") String itemCode)
            throws RuleViolationException {
        MenuItem item = service.find(itemCode);

        String list;
        if (item.allergens().isEmpty()) {
            list = "none recorded in our data";
        } else {
            list = String.join(", ", item.allergens());
        }

        return item.name() + ": allergens " + list + ". Data may be incomplete - customers must confirm with staff.";
    }

    /** How the AI must show a quote in the chat: items first, then the money lines, with Subtotal and Total in bold. */
    static final String BREAKDOWN = "Show the customer the quote like this: each item on its own line with its price "
            + "(no dashes or bullets), then an empty line, then **Subtotal: RMx.xx**, then the service charge or "
            + "container fee line, then **Total: RMx.xx**. Do not show 'Before rounding' or rule codes like K3 or K4.";

    @Tool("Calculate the total price for a set of menu items WITHOUT placing the order. "
            + "Applies all house rules automatically: the afternoon free-toast promotion, the "
            + "weekday rush-hour drink limit, dine-in service charge or takeaway container fee, "
            + "and rounding to the nearest 5 sen. Always call this before placeOrder so the "
            + "customer can confirm the price first.")
    public String quoteOrder(@ToolMemoryId String chatSessionId,
                             @P("the items the customer wants, written as CODExQUANTITY pairs separated by commas, e.g. D01x2,F03x1"
                                     + "add a colon and a note after an item for a preparation request on that item only, "
                                     + "e.g. D01x1:less sugar,F06x1:no egg no sambal,F03x2") String items,
                             @P("true if the customer is eating in the shop, false if this is a takeaway order") boolean dineIn)
            throws RuleViolationException, DataAccessException {
        Quote q = service.quote(MyKopitiamService.parseItems(items), dineIn);

        String quoteRef = nextQuoteRef();

        StoredQuote newQuote = new StoredQuote(quoteRef, chatSessionId, items, dineIn, q.totalSen(), Instant.now(clock).toString());
        quotes.append(newQuote);

        if (dineIn) {
            int tableNo = AppState.get().getTableNo();
            if (AppState.get().isDineIn() && tableNo > 0) {
                return q.describe()
                        + "\n[Quote only - not ordered yet. Customer is already seated at Table " + tableNo
                        + ". " + BREAKDOWN + " Then ask if they want to confirm. Once they say yes, call placeOrder with \"" + tableNo + "\".]";
            }
            return q.describe()
                    + "\n[Quote only - not ordered yet. " + BREAKDOWN + " Then ask for their table number to place the order.]";
        } else {
            return q.describe()
                    + "\n[Quote only - not ordered yet. " + BREAKDOWN + " Then ask if they want to confirm. Once they say yes, call placeOrder with \"TAKEAWAY\".]";
        }
    }

    private final Object idLock = new Object();
    private int quoteCounter = -1;   // -1 = not yet initialised
    private int orderCounter = -1;

    private String nextQuoteRef() throws DataAccessException {
        synchronized (idLock) {
            if (quoteCounter < 0) {
                quoteCounter = highestSuffix(quotes.findAll().stream().map(StoredQuote::quoteRef).toList(), "QT-");
            }
            quoteCounter++;
            return String.format("QT-%04d", quoteCounter);
        }
    }

    private String nextOrderId() throws DataAccessException {
        synchronized (idLock) {
            if (orderCounter < 0) {
                orderCounter = highestSuffix(orders.findAll().stream().map(OrderRecord::orderId).toList(), "KO-");
            }
            orderCounter++;
            return String.format("KO-%04d", orderCounter);
        }
    }

    private static int highestSuffix(List<String> ids, String prefix) {
        int max = 0;
        for (String id : ids) {
            if (id != null && id.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
                } catch (NumberFormatException ignored) { }
            }
        }
        return max;
    }

    @Tool("Create and place a new order after the customer agrees to the quoted price from quoteOrder. "
            + "This tool generates and returns the new order ID (e.g., KO-0001). "
            + "For dine-in, pass the customer's table number. For takeaway, pass \"TAKEAWAY\".")
    public String placeOrder(@ToolMemoryId String chatSessionId,
                             @P("table number (1 to 12, e.g. \"8\") for dine-in, or \"TAKEAWAY\" for takeaway") String tableNumber)
            throws RuleViolationException, DataAccessException {
        boolean noTableGiven = (tableNumber == null || tableNumber.isBlank());
        int chosenTable = AppState.get().getTableNo();

        if (noTableGiven && chosenTable > 0) {
            tableNumber = String.valueOf(chosenTable);
        }

        if (tableNumber == null || tableNumber.isBlank()) {
            throw new RuleViolationException("TABLE",
                    "Please tell me your table number, or say TAKEAWAY if this is a takeaway order.");
        }


        StoredQuote stored = findLatestQuoteForSession(chatSessionId);
        if (stored == null) {
            throw new RuleViolationException("QUOTE",
                    "No recent quote found for this conversation. Please ask for a quote first.");
        }

        boolean customerSaysTakeaway = tableNumber.trim().equalsIgnoreCase("TAKEAWAY");
        if (stored.dineIn() == customerSaysTakeaway) {
            throw new RuleViolationException("TABLE",
                    "Table choice does not match the dine-in/takeaway option in your quote.");
        }

        String normalizedTable = "TAKEAWAY";
        if (!customerSaysTakeaway) {
            try {
                int tableNo = Integer.parseInt(tableNumber.trim());
                if (tableNo < 1 || tableNo > OrderRecord.MAX_TABLES) {
                    throw new RuleViolationException("TABLE",
                            "Invalid table number '" + tableNumber + "'. Our kopitiam only has tables 1 to "
                                    + OrderRecord.MAX_TABLES + ".");
                }
                normalizedTable = String.valueOf(tableNo);
            } catch (NumberFormatException e) {
                throw new RuleViolationException("TABLE",
                        "Invalid table number '" + tableNumber + "'. Please provide a table number from 1 to "
                                + OrderRecord.MAX_TABLES + ".");
            }
        }

        long subtotalForTreatCheck = service.calculateSubtotalOnly(MyKopitiamService.parseItems(stored.items()));
        boolean freeToast = service.qualifiesForTreat(subtotalForTreatCheck);

        // K1 reminder once per quote: the next placeOrder for the same quote ("place it anyway") places it
        String reminder = service.checkPromotionReminder(subtotalForTreatCheck);
        if (reminder != null && remindedQuotes.add(stored.quoteRef())) {
            return reminder + " Let me know if you'd like to add more, or say \"place it anyway\" to continue as is.";
        }

        String orderId = nextOrderId();

        OrderRecord record = new OrderRecord(orderId, chatSessionId, normalizedTable, stored.items(), stored.dineIn(),
                stored.totalSen(), freeToast, stored.quoteRef(), OrderRecord.STATUS_RECEIVED,
                Instant.now(clock).toString());

        orders.append(record);

        return "Order " + orderId + " placed. Total " + Money.rm(stored.totalSen())
                + ". Please keep this order ID (" + orderId + ") to check your order status later.";
    }

    private StoredQuote findLatestQuoteForSession(String chatSessionId) throws DataAccessException {
        StoredQuote latest = null;
        for (StoredQuote q : quotes.findAll()) {
            if (q.chatSessionId().equalsIgnoreCase(chatSessionId)) {
                latest = q;
            }
        }
        return latest;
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

    @Tool("Check the status and ordered items of a previously placed order by its order ID.")
    public String checkOrderStatus(@ToolMemoryId String chatSessionId,          // CHANGE 1: new parameter (the id of the current chat)
                                   @P("order ID, e.g. KO-0001") String orderId) throws DataAccessException {
        OrderRecord found = findOrder(orderId);

        // CHANGE 2: the old check only tested "does the order exist?". Now the customer must also be allowed to see it.
        if (found == null || !canSee(found, chatSessionId)) {
            return "No order found with ID " + orderId + ". Please check the order ID and try again.";
        }

        long minutesAgo = minutesSince(found.orderTime());

        StringBuilder sb = new StringBuilder();
        sb.append("Order ").append(found.orderId()).append(": status is ").append(found.status()).append(".\n");
        sb.append("Table/Type: ").append(found.tableNumber()).append("\n");
        sb.append("Items: ").append(found.items());
        if (found.freeToast()) {
            sb.append(" + 1x Kaya Toast (K01, FREE)");
        }
        sb.append("\nTotal: ").append(Money.rm(found.totalSen())).append("\n");
        sb.append("Placed ").append(minutesAgo).append(" minute(s) ago.\n");
        if (minutesAgo > 15 && !OrderRecord.STATUS_CANCELLED.equalsIgnoreCase(found.status())) {
            sb.append("This is taking longer than usual - please check with our counter staff.");
        }
        return sb.toString();
    }

    private boolean canSee(OrderRecord order, String chatSessionId) {
        if (order.chatSessionId().equalsIgnoreCase(chatSessionId)) {
            return true;                                   // same chat
        }
        AppState app = AppState.get();
        int tableNo = app.getTableNo();                    // the table chosen in the app, not typed to the AI
        return app.isDineIn() && tableNo > 0
                && String.valueOf(tableNo).equalsIgnoreCase(order.tableNumber().trim())
                && minutesSince(order.orderTime()) <= 180; // same table, and the order is recent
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

    @Tool("Cancel a previously placed order by its order ID (e.g. KO-0001). "
            + "Only orders belonging to the current customer session and placed within 5 minutes can be cancelled.")
    public String cancelOrder(@ToolMemoryId String chatSessionId,
                              @P("the order ID to cancel, e.g. KO-0001") String orderId)
            throws RuleViolationException, DataAccessException {
        if (orderId == null || orderId.isBlank()) {
            throw new MyKopitiamExceptions.OrderCancellationException("Please provide your order ID (e.g. KO-0001).");
        }

        String targetId = orderId.trim();
        List<OrderRecord> allOrders = orders.findAll();

        int targetIndex = -1;
        for (int i = 0; i < allOrders.size(); i++) {
            if (allOrders.get(i).orderId().equalsIgnoreCase(targetId)) {
                targetIndex = i;
                break;
            }
        }

        if (targetIndex == -1) {
            throw new MyKopitiamExceptions.OrderCancellationException("No order found with ID " + targetId + ".");
        }

        OrderRecord existing = allOrders.get(targetIndex);
        if (!existing.chatSessionId().equalsIgnoreCase(chatSessionId)) {
            throw new MyKopitiamExceptions.OrderCancellationException(
                    "Order " + existing.orderId() + " does not belong to this session.");
        }

        OrderRecord cancelled = service.cancelOrder(existing);
        allOrders.set(targetIndex, cancelled);
        orders.saveAll(allOrders);

        return "Order " + cancelled.orderId() + " has been cancelled.";
    }

}