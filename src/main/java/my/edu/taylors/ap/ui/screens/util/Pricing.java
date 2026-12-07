// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import my.edu.taylors.ap.ui.screens.model.PriceBreakdown;

/**
 * Service charge and cash rounding, in sen (integer maths only).
 *
 * The rates are read off the Figma frames: dine in RM7.40 → service RM0.59 → rounding
 * RM0.01 → total RM8.00 (8 % service charge rounded half-up to the sen, then the total
 * rounded to the nearest 5 sen). The takeaway receipt (frame 12) shows
 * "Service charge (takeaway) RM0.00", so takeaway has no service charge.
 * Replace them with the group project's house rules if those say otherwise.
 */
public final class Pricing {

    /** Service charge in percent. */
    public static final int SERVICE_CHARGE_PERCENT = 8;
    /** Totals are rounded to the nearest multiple of this many sen. */
    public static final int ROUND_TO_SEN = 5;

    private Pricing() {
    }

    public static PriceBreakdown compute(long subtotalSen, boolean dineIn) {
        if (subtotalSen < 0) {
            throw new IllegalArgumentException("subtotal must not be negative");
        }
        if (subtotalSen == 0) {
            return PriceBreakdown.ZERO;
        }
        long service = dineIn ? (subtotalSen * SERVICE_CHARGE_PERCENT + 50) / 100 : 0;
        long beforeRounding = subtotalSen + service;
        long rounded = ((beforeRounding + ROUND_TO_SEN / 2) / ROUND_TO_SEN) * ROUND_TO_SEN;
        return new PriceBreakdown(subtotalSen, service, rounded - beforeRounding, rounded);
    }
}
