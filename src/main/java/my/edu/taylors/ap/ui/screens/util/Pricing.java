// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamService;
import my.edu.taylors.ap.scenario.mine.OrderRequest;
import my.edu.taylors.ap.scenario.mine.Quote;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.PriceBreakdown;

import java.util.List;

/**
 * Prices an order in sen (integer maths only).
 * <p>
 * Once {@link #install} has been called (by RealScreensApp) every price comes from the real
 * {@link MyKopitiamService#quote}, so K1 (free Kaya Toast), K2 (Teh Tarik cap), K3 (service
 * charge / container fee) and K4 (5-sen rounding) are the group's seeded house rules.
 * Without it (the standalone preview) the old Figma-based sample maths is used.
 */
public final class Pricing {

    static final String QUILLMARK = "generated";

    /** Sample service charge used only by the standalone preview. */
    public static final int SERVICE_CHARGE_PERCENT = 8;
    /** Totals are rounded to the nearest multiple of this many sen (preview maths). */
    public static final int ROUND_TO_SEN = 5;

    private static MyKopitiamService service;
    private static int serviceChargePercent = SERVICE_CHARGE_PERCENT;

    private Pricing() {
    }

    /** Switches pricing to the real house rules. */
    public static void install(MyKopitiamService realService, int seededServiceChargePercent) {
        service = realService;
        serviceChargePercent = seededServiceChargePercent;
    }

    /** "Service charge (6%)" for dine in, "Container fee" for takeaway (real rules). */
    public static String feeLabel(boolean dineIn) {
        if (service == null) {
            return dineIn ? "Service charge (" + SERVICE_CHARGE_PERCENT + "%)" : "Service charge (takeaway)";
        }
        return dineIn ? "Service charge (" + serviceChargePercent + "%)" : "Container fee (takeaway)";
    }

    /** Prices the cart with the real house rules, or with the sample maths when not installed. */
    public static PriceBreakdown compute(List<CartLine> lines, boolean dineIn) {
        long subtotal = 0;
        for (CartLine line : lines) {
            subtotal += line.lineTotalSen();
        }
        if (service == null || lines.isEmpty()) {
            return compute(subtotal, dineIn);
        }
        List<OrderRequest.OrderLine> request = lines.stream()
                .map(l -> new OrderRequest.OrderLine(l.item().code(), l.quantity(), l.note()))
                .toList();
        try {
            Quote quote = service.quote(request, dineIn);
            long fee = dineIn ? quote.serviceChargeSen() : quote.containerFeeSen();
            String note = quote.freeToastApplied()
                    ? "K1 afternoon treat: 1 free Kaya Toast is added to your order." : "";
            return new PriceBreakdown(quote.subtotalSen(), fee, quote.totalSen() - quote.unroundedSen(),
                    quote.totalSen(), note, "");
        } catch (RuleViolationException e) {
            return new PriceBreakdown(subtotal, 0, 0, subtotal, "", e.getMessage());
        }
    }

    /** Sample maths for the standalone preview (8 % service charge, nearest 5 sen). */
    public static PriceBreakdown compute(long subtotalSen, boolean dineIn) {
        if (subtotalSen < 0) {
            throw new IllegalArgumentException("subtotal must not be negative");
        }
        if (subtotalSen == 0) {
            return PriceBreakdown.ZERO;
        }
        long fee = dineIn ? (subtotalSen * SERVICE_CHARGE_PERCENT + 50) / 100 : 0;
        long beforeRounding = subtotalSen + fee;
        long rounded = ((beforeRounding + ROUND_TO_SEN / 2) / ROUND_TO_SEN) * ROUND_TO_SEN;
        return new PriceBreakdown(subtotalSen, fee, rounded - beforeRounding, rounded);
    }
}
