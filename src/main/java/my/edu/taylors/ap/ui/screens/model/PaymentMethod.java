// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

/** Payment methods from the staff payment screen (frame 18). */
public enum PaymentMethod {
    CASH("💵", "Cash"),
    CARD("💳", "Card"),
    DUITNOW_QR("📱", "DuitNow QR"),
    TOUCH_N_GO("🔵", "Touch 'n Go");

    /** Card payments need at least RM10 ("Card (RM10+)" on the customer receipt). */
    public static final int CARD_MIN_SEN = 1000;

    private final String icon;
    private final String label;

    PaymentMethod(String icon, String label) {
        this.icon = icon;
        this.label = label;
    }

    public String icon() {
        return icon;
    }

    public String label() {
        return label;
    }
}
