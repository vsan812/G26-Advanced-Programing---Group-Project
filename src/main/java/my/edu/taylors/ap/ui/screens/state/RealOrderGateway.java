// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-12
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.state;

import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.mine.MyKopitiamService;
import my.edu.taylors.ap.scenario.mine.MyKopitiamTools;
import my.edu.taylors.ap.scenario.mine.OrderRecord;
import my.edu.taylors.ap.scenario.mine.OrderRequest;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.ui.screens.util.AiErrors;
import my.edu.taylors.ap.ui.screens.util.TraceWindow;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real orders: uses the same {@link MyKopitiamTools} the AI agent uses (quote, place, cancel), so
 * order ids, the saved {@link OrderRecord} and the house rules are exactly the agent's.
 */
public final class RealOrderGateway implements OrderGateway {

    static final String QUILLMARK = "generated";

    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_READY = "READY";

    private static final Pattern PLACED = Pattern.compile("Order (KO-\\d+) placed");

    private final MyKopitiamTools tools;
    private final JsonStore<OrderRecord> orders;
    private final JsonStore<my.edu.taylors.ap.scenario.mine.StoredQuote> quotes;
    private final Clock clock;

    public RealOrderGateway(MyKopitiamTools tools, JsonStore<OrderRecord> orders,
                            JsonStore<my.edu.taylors.ap.scenario.mine.StoredQuote> quotes, Clock clock) {
        this.tools = tools;
        this.orders = orders;
        this.quotes = quotes;
        this.clock = clock;
    }

    @Override
    public QuoteSeen latestQuote(String sessionId) {
        try {
            my.edu.taylors.ap.scenario.mine.StoredQuote latest = null;
            for (my.edu.taylors.ap.scenario.mine.StoredQuote q : quotes.findAll()) {
                if (q.chatSessionId().equalsIgnoreCase(sessionId)) {
                    latest = q;
                }
            }
            if (latest == null) {
                return null;
            }
            List<Line> lines = new ArrayList<>();
            for (OrderRequest.OrderLine l : MyKopitiamService.parseItems(latest.items())) {
                lines.add(new Line(l.itemCode(), l.quantity(), l.note() == null ? "" : l.note()));
            }
            return new QuoteSeen(latest.quoteRef(), lines);
        } catch (Exception e) {
            return null;     // no readable quote: the chat simply shows no cart
        }
    }

    @Override
    public String checkWithTool(String sessionId, List<CartLine> lines, boolean dineIn) {
        StringBuilder items = new StringBuilder();
        for (CartLine line : lines) {
            if (items.length() > 0) {
                items.append(',');
            }
            items.append(line.item().code()).append('x').append(line.quantity());
        }
        TraceWindow.note("tool.call", "tool", "quoteOrder", "by", "app", "items", items.toString(),
                "dineIn", String.valueOf(dineIn));
        try {
            String result = tools.quoteOrder(sessionId, items.toString(), dineIn);
            TraceWindow.note("tool.result", "tool", "quoteOrder", "by", "app", "failed", "false",
                    "result", result == null ? "" : result.replaceAll("\\s+", " "));
            return null;
        } catch (RuleViolationException e) {
            TraceWindow.note("rule.violation", "tool", "quoteOrder", "by", "app",
                    "error", e.getClass().getSimpleName(), "message", String.valueOf(e.getMessage()));
            return AiErrors.forCustomer(e);
        } catch (Exception e) {
            // a system problem (not a house rule) must not stop the customer's order
            TraceWindow.note("error", "tool", "quoteOrder", "by", "app", "message", String.valueOf(e.getMessage()));
            return null;
        }
    }

    //tool and trace information
    @FunctionalInterface
    private interface ToolCall {
        String run() throws Exception;
    }

    private String traced(String tool, String args, ToolCall call) throws Exception {
        TraceWindow.note("tool.call", "tool", tool, "by", "app", "args", args);
        try {
            String result = call.run();
            TraceWindow.note("tool.result", "tool", tool, "by", "app", "failed", "false",
                    "result", result == null ? "" : result.replaceAll("\\s+", " "));
            return result;
        } catch (RuleViolationException e) {
            TraceWindow.note("rule.violation", "tool", tool, "by", "app",
                    "error", e.getClass().getSimpleName(), "message", String.valueOf(e.getMessage()));
            throw e;
        }
    }

    @Override
    public String place(String sessionId, List<CartLine> lines, boolean dineIn, int tableNo) throws Exception {
        StringBuilder items = new StringBuilder();
        for (CartLine line : lines) {
            if (items.length() > 0) {
                items.append(',');
            }
            items.append(line.item().code()).append('x').append(line.quantity());
            String note = line.note().replace(",", " ").replace(":", " ").trim();
            if (!note.isEmpty()) {
                items.append(':').append(note);
            }
        }

        String itemText = items.toString();
        String table = dineIn ? String.valueOf(tableNo) : "TAKEAWAY";
        traced("quoteOrder", "{\"dineIn\":" + dineIn + ",\"items\":\"" + itemText + "\"}",
                () -> tools.quoteOrder(sessionId, itemText, dineIn));
        String result = traced("placeOrder", "{\"tableNumber\":\"" + table + "\"}",
                () -> tools.placeOrder(sessionId, table));

        Matcher m = PLACED.matcher(result);
        if (m.find()) {
            TraceWindow.note("app.order.placed", "orderId", m.group(1), "items", items.toString(),
                    "where", dineIn ? "table " + tableNo : "takeaway");
            return m.group(1);
        }
        if (result.contains("away from a free Kaya Toast")) {
            // The core placeOrder answers the K1 "almost a free toast" reminder instead of placing the order.
            // The app already told the customer about the treat, so the order is saved from the quote just made.
            String placedId = placeFromLatestQuote(sessionId, dineIn ? String.valueOf(tableNo) : "TAKEAWAY");
            TraceWindow.note("app.order.placed", "orderId", placedId, "items", items.toString(),
                    "where", dineIn ? "table " + tableNo : "takeaway");
            return placedId;
        }
        throw new IllegalStateException(result);
    }

    /** Same record as MyKopitiamTools.placeOrder writes (KO-nnnn id, RECEIVED, no free toast). */
    private synchronized String placeFromLatestQuote(String sessionId, String table) throws DataAccessException {
        my.edu.taylors.ap.scenario.mine.StoredQuote latest = null;
        for (my.edu.taylors.ap.scenario.mine.StoredQuote q : quotes.findAll()) {
            if (q.chatSessionId().equalsIgnoreCase(sessionId)) {
                latest = q;
            }
        }
        if (latest == null) {
            throw new IllegalStateException("No quote found for this order. Please try again.");
        }
        String orderId = String.format("KO-%04d", orders.findAll().size() + 1);
        orders.append(new OrderRecord(orderId, sessionId, table, latest.items(), latest.dineIn(),
                latest.totalSen(), false, latest.quoteRef(), OrderRecord.STATUS_RECEIVED,
                Instant.now(clock).toString()));
        return orderId;
    }

    @Override
    public List<Placed> ordersOf(String sessionId) {
        List<Placed> result = new ArrayList<>();
        try {
            for (OrderRecord o : orders.findAll()) {
                if (!sessionId.equals(o.chatSessionId())) {
                    continue;
                }
                List<Line> lines = new ArrayList<>();
                try {
                    for (OrderRequest.OrderLine l : MyKopitiamService.parseItems(o.items())) {
                        lines.add(new Line(l.itemCode(), l.quantity(), l.note() == null ? "" : l.note()));
                    }
                } catch (Exception e) {
                    continue;
                }
                int table = 0;
                if (o.dineIn()) {
                    try {
                        table = Integer.parseInt(o.tableNumber().trim());
                    } catch (NumberFormatException ignored) {
                        table = 0;
                    }
                }
                result.add(new Placed(o.orderId(), o.dineIn(), table, Instant.parse(o.orderTime()),
                        OrderRecord.STATUS_CANCELLED.equalsIgnoreCase(o.status()), lines, o.status()));
            }
        } catch (DataAccessException | RuntimeException e) {
            System.err.println("Could not read orders.json: " + e.getMessage());
        }
        return result;
    }

    @Override
    public void cancel(String sessionId, String orderId) throws Exception {
        traced("cancelOrder", "{\"orderId\":\"" + orderId + "\"}",
                () -> tools.cancelOrder(sessionId, orderId));
        TraceWindow.note("app.order.cancelled", "orderId", orderId);
    }

    @Override
    public synchronized void complete(String orderId) {
        update(o -> o.orderId().equalsIgnoreCase(orderId), STATUS_COMPLETED);
    }

    @Override
    public synchronized void ready(String orderId) {
        update(o -> o.orderId().equalsIgnoreCase(orderId) && OrderRecord.STATUS_RECEIVED.equalsIgnoreCase(o.status()),
                STATUS_READY);
    }

    @Override
    public synchronized void staffCancel(String orderId) {
        update(o -> o.orderId().equalsIgnoreCase(orderId), OrderRecord.STATUS_CANCELLED);
        TraceWindow.note("staff.order.cancelled", "orderId", orderId, "by", "staff");
    }

    @Override
    public synchronized void completeTable(int tableNo) {
        update(o -> o.dineIn() && String.valueOf(tableNo).equals(o.tableNumber().trim()), STATUS_COMPLETED);
    }

    private void update(java.util.function.Predicate<OrderRecord> which, String newStatus) {
        try {
            List<OrderRecord> all = new ArrayList<>(orders.findAll());
            boolean changed = false;
            for (int i = 0; i < all.size(); i++) {
                OrderRecord o = all.get(i);
                boolean open = OrderRecord.STATUS_RECEIVED.equalsIgnoreCase(o.status())
                        || STATUS_READY.equalsIgnoreCase(o.status());
                if (open && which.test(o)) {
                    all.set(i, o.withStatus(newStatus));
                    changed = true;
                }
            }
            if (changed) {
                orders.saveAll(all);
            }
        } catch (DataAccessException e) {
            System.err.println("Could not update orders.json: " + e.getMessage());
        }
    }

    @Override
    public Snapshot today(String excludeSession) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Set<Integer> tables = new HashSet<>();
        int ahead = 0;
        LocalDate today = LocalDate.now(clock);
        try {
            for (OrderRecord o : orders.findAll()) {
                if (!placedOn(o, today) || OrderRecord.STATUS_CANCELLED.equalsIgnoreCase(o.status())) {
                    continue;
                }
                try {
                    for (OrderRequest.OrderLine l : MyKopitiamService.parseItems(o.items())) {
                        counts.merge(l.itemCode().toUpperCase(), l.quantity(), Integer::sum);
                    }
                } catch (Exception ignored) {
                    // an unreadable item list only means it is not counted
                }
                if (o.freeToast()) {
                    counts.merge(my.edu.taylors.ap.scenario.mine.MyKopitiamRules.KAYA_TOAST.toUpperCase(), 1, Integer::sum);
                }
                boolean waiting = OrderRecord.STATUS_RECEIVED.equalsIgnoreCase(o.status());
                boolean ready = STATUS_READY.equalsIgnoreCase(o.status());
                if (waiting && !o.chatSessionId().equals(excludeSession)) {
                    ahead++;
                }
                if (waiting || ready) {
                    if (o.dineIn()) {
                        try {
                            tables.add(Integer.parseInt(o.tableNumber().trim()));
                        } catch (NumberFormatException ignored) {
                            // not a table number
                        }
                    }
                }
            }
        } catch (DataAccessException e) {
            return Snapshot.EMPTY;
        }
        return new Snapshot(counts, ahead, tables);
    }

    private boolean placedOn(OrderRecord o, LocalDate day) {
        try {
            return Instant.parse(o.orderTime()).atZone(clock.getZone()).toLocalDate().equals(day);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
