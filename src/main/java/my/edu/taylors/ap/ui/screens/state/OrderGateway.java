// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-12
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.state;

import my.edu.taylors.ap.ui.screens.model.CartLine;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The UI's door to the real order data (runtime/orders.json). Installed by RealScreensApp;
 * without it the standalone preview keeps everything in memory.
 */
public interface OrderGateway {

    String QUILLMARK = "generated";

    /**
     * What today's real orders say. Nothing here identifies a customer: only item counts,
     * how many orders are still waiting, and which tables have an open dine-in order.
     */
    record Snapshot(Map<String, Integer> itemCounts, int ordersAhead, Set<Integer> occupiedTables) {

        public static final Snapshot EMPTY = new Snapshot(Map.of(), 0, Set.of());
    }

    /** One item line of a saved order. */
    record Line(String code, int quantity, String note) {
    }

    /**
     * A saved order that belongs to one customer session (also orders the AI placed in chat).
     * {@code status} is its orders.json status (RECEIVED, READY, COMPLETED = paid, CANCELLED).
     */
    record Placed(String id, boolean dineIn, int tableNo, java.time.Instant time, boolean cancelled,
                  List<Line> lines, String status) {
    }

    /** Saved orders of this customer session, from runtime/orders.json. */
    List<Placed> ordersOf(String sessionId);

    /** Saves the order through the real tools and returns the real order id, e.g. KO-0007. */
    String place(String sessionId, List<CartLine> lines, boolean dineIn, int tableNo) throws Exception;

    /**
     * Tool first: runs the real quoteOrder tool for these lines (same rules as the agent). Returns null when the
     * tool accepts them, or the customer-facing reason when a house rule refuses. The cart only displays
     * what the tool accepted. Without a gateway (standalone preview) nothing is checked.
     */
    default String checkWithTool(String sessionId, List<CartLine> lines, boolean dineIn) {
        return null;
    }

    /** A quote the real quoteOrder tool saved (runtime/quotes.json): its reference and item lines. */
    record QuoteSeen(String ref, List<Line> lines) {
    }

    /** The newest quote saved for this customer session, or null (also null in the standalone preview). */
    default QuoteSeen latestQuote(String sessionId) {
        return null;
    }

    /** Cancels an order through the real tool (only the session that placed it, within its time limit). */
    void cancel(String sessionId, String orderId) throws Exception;

    /** Staff cancels an open order (RECEIVED or READY). Does nothing in the standalone preview. */
    default void staffCancel(String orderId) {
    }

    /** Staff took payment: the order is finished (status COMPLETED). */
    void complete(String orderId);

    /** Staff cleared a table: its open dine-in orders are finished. */
    void completeTable(int tableNo);

    /** Staff marked the order ready: it no longer counts as "ahead" in the queue. */
    void ready(String orderId);

    /** Today's counts (item popularity, queue length, busy tables). */
    default Snapshot today() {
        return today("");
    }

    /** Same, but the queue length leaves out this customer's own orders ("ahead of YOU"). */
    Snapshot today(String excludeSession);
}
