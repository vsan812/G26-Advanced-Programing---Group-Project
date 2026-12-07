// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.util.List;

/**
 * An order as the customer checks it ("Check your order") or as it was sent.
 * {@code orderId} is empty for a preview that has not been sent yet.
 * {@code dineIn} mirrors the boolean in the skeleton's {@code scenario.mine.OrderRequest};
 * in the group project, convert this into an {@code OrderRequest}.
 */
public record OrderDraft(String orderId,
                         boolean dineIn,
                         int tableNo,
                         int pax,
                         List<CartLine> lines,
                         PriceBreakdown price,
                         List<String> allergies) {

    public OrderDraft {
        orderId = orderId == null ? "" : orderId;
        lines = List.copyOf(lines);
        allergies = List.copyOf(allergies);
    }

    public int itemCount() {
        int count = 0;
        for (CartLine line : lines) {
            count += line.quantity();
        }
        return count;
    }

    /** "Table 6 · Dine in" or "Takeaway". */
    public String whereLabel() {
        return dineIn ? "Table " + tableNo + " · Dine in" : "Takeaway";
    }
}
