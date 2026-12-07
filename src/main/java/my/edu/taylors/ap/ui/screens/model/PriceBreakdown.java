// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

/**
 * Subtotal → service charge (or takeaway container fee) → rounding → total, all in sen.
 * {@code roundingSen} can be negative (e.g. RM7.92 rounds down to RM7.90).
 * {@code note} is a friendly message from the house rules (e.g. the free Kaya Toast);
 * {@code violation} is not empty when the order breaks a house rule (the order cannot be sent).
 */
public record PriceBreakdown(long subtotalSen, long serviceChargeSen, long roundingSen, long totalSen,
                             String note, String violation) {

    public static final PriceBreakdown ZERO = new PriceBreakdown(0, 0, 0, 0);

    public PriceBreakdown {
        note = note == null ? "" : note;
        violation = violation == null ? "" : violation;
    }

    public PriceBreakdown(long subtotalSen, long serviceChargeSen, long roundingSen, long totalSen) {
        this(subtotalSen, serviceChargeSen, roundingSen, totalSen, "", "");
    }

    public boolean violatesRule() {
        return !violation.isEmpty();
    }
}
