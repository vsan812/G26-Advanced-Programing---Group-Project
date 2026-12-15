// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.Money;

/**
 * Counter-only sales that staff add to a bill at payment time: the 300 g house-made kaya jar (faq.md).
 * The jar has no menu code and is NOT in menu.json or orders.json, and this class is deliberately NOT a
 * LangChain4j tool: the model must never be able to add a jar (threat 4 stays blocked by the guardrails).
 * <p>
 * Rules: jars do not count towards K1 (free Kaya Toast threshold) or K3 (service charge / container fee),
 * because they are a retail item sold over the counter, not part of a menu order. K4 rounding (nearest 5 sen)
 * is applied with the same {@link Money#roundToNearest5Sen} as every order.
 */
public final class CounterSale {

    static final String QUILLMARK = "generated";

    /** Price of one 300 g kaya jar, in sen (RM15.00). */
    public static final long KAYA_JAR_PRICE_SEN = 1500;
    /** Most jars staff can put on one bill. */
    public static final int MAX_JARS_PER_BILL = 10;
    public static final String KAYA_JAR_NAME = "Kaya jar 300 g (counter)";

    /** Jars on one bill: subtotal = quantity x unit price; total = subtotal rounded by K4. */
    public record Jars(int quantity, long unitSen, long subtotalSen, long roundingSen, long totalSen) {
        static final String QUILLMARK = "generated";
        public static final Jars NONE = new Jars(0, KAYA_JAR_PRICE_SEN, 0, 0, 0);
    }

    private CounterSale() {
    }

    /** Prices {@code quantity} kaya jars (0 to {@link #MAX_JARS_PER_BILL}). */
    public static Jars kayaJars(int quantity) {
        return price(quantity, KAYA_JAR_PRICE_SEN);
    }

    /** Same maths with any unit price (package-private so the rounding can be tested with an odd price). */
    static Jars price(int quantity, long unitSen) {
        if (quantity < 0 || quantity > MAX_JARS_PER_BILL) {
            throw new IllegalArgumentException("Kaya jars per bill must be between 0 and " + MAX_JARS_PER_BILL);
        }
        if (unitSen <= 0) {
            throw new IllegalArgumentException("unit price must be positive");
        }
        long subtotal = unitSen * quantity;
        long total = Money.roundToNearest5Sen(subtotal);
        return new Jars(quantity, unitSen, subtotal, total - subtotal, total);
    }
}
