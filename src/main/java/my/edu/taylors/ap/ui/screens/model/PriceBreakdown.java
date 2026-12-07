// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

/**
 * Subtotal → service charge → rounding → total, all in sen.
 * {@code roundingSen} can be negative (e.g. RM7.92 rounds down to RM7.90).
 */
public record PriceBreakdown(long subtotalSen, long serviceChargeSen, long roundingSen, long totalSen) {

    public static final PriceBreakdown ZERO = new PriceBreakdown(0, 0, 0, 0);
}
