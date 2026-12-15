// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.util.ArrayList;
import java.util.List;

import my.edu.taylors.ap.scenario.mine.CounterSale;

/**
 * What staff collect in one go (frame 18 "Bills to collect"): all unpaid orders of a table,
 * or one takeaway order. Totals are the sum of the orders' own (already rounded) totals, plus any
 * kaya jars staff added at the counter ({@code kayaJars}, priced by {@link CounterSale}).
 */
public record Bill(String key, boolean dineIn, int tableNo, int pax, List<SentOrder> orders, int kayaJars) {

    public Bill {
        orders = List.copyOf(orders);
    }

    /** A bill with no kaya jars. */
    public Bill(String key, boolean dineIn, int tableNo, int pax, List<SentOrder> orders) {
        this(key, dineIn, tableNo, pax, orders, 0);
    }

    /** "Table 6" or "TA-001". */
    public String title() {
        return dineIn ? "Table " + tableNo : orders.get(0).id();
    }

    /** The counter jars on this bill (quantity 0 = none). */
    public CounterSale.Jars jars() {
        return CounterSale.kayaJars(kayaJars);
    }

    /**
     * Orders' breakdowns added up, plus the jars: the jar subtotal goes into the subtotal, the jar rounding into
     * the rounding; the service charge / container fee is the orders' only (jars are exempt from K1 and K3).
     */
    public PriceBreakdown price() {
        long subtotal = 0;
        long service = 0;
        long rounding = 0;
        long total = 0;
        for (SentOrder o : orders) {
            PriceBreakdown p = o.order().price();
            subtotal += p.subtotalSen();
            service += p.serviceChargeSen();
            rounding += p.roundingSen();
            total += p.totalSen();
        }
        CounterSale.Jars jars = jars();
        subtotal += jars.subtotalSen();
        rounding += jars.roundingSen();
        total += jars.totalSen();
        return new PriceBreakdown(subtotal, service, rounding, total);
    }

    public int itemCount() {
        int n = 0;
        for (SentOrder o : orders) {
            n += o.order().itemCount();
        }
        return n;
    }

    public List<CartLine> lines() {
        List<CartLine> lines = new ArrayList<>();
        for (SentOrder o : orders) {
            lines.addAll(o.order().lines());
        }
        return lines;
    }

    public List<String> orderIds() {
        List<String> ids = new ArrayList<>();
        for (SentOrder o : orders) {
            ids.add(o.id());
        }
        return ids;
    }

    /** True while any order of the bill is still being prepared. */
    public boolean anyInKitchen() {
        for (SentOrder o : orders) {
            if (o.isInKitchen()) {
                return true;
            }
        }
        return false;
    }
}
