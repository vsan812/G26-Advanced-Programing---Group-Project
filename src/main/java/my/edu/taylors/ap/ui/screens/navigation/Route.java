// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.navigation;

/**
 * One constant per screen. Paths are relative to the
 * {@code my/edu/taylors/ap/ui/screens/} resource folder.
 *
 * <pre>
 * LANDING ──Start ordering──▶ SEATING ──Start ordering──▶ MAIN_PAGE ◀──tabs──▶ ORDER_PAGE
 *    ▲  (logo in the header always returns here)            (chat flow, frames 5–10)
 *                                         View receipt / Sent orders ──▶ RECEIPT ──Order more──▶ MAIN_PAGE
 * LANDING ──Staff login──▶ STAFF_LOGIN ──PIN──▶ STAFF_TABLES ◀─sidebar─▶ STAFF_ORDERS / STAFF_PAYMENT / STAFF_STOCK
 * </pre>
 */
public enum Route {

    /** Figma frame 1: "Laptop - Main page" (node 124:3) – customer or staff. */
    LANDING("fxml/landing.fxml", "Lee Yi San Kopitiam"),

    /** Figma frames 2 + 3: "Customer Dine in" (124:306) and "Customer Take away" (124:716). */
    SEATING("fxml/seating.fxml", "Let's get you seated · Lee Yi San Kopitiam"),

    /** Figma frame 4 "Customer Main page" (124:1817) + chat frames 5, 6, 8, 9. */
    MAIN_PAGE("fxml/main-page.fxml", "Menu · Lee Yi San Kopitiam"),

    /** Figma frame 7 "Customer Order Cart View" (124:1286) + frame 10 (124:5463). */
    ORDER_PAGE("fxml/order-page.fxml", "Your order · Lee Yi San Kopitiam"),

    /** Figma frames 11–13: receipt dine in (124:5802), takeaway (124:6114), cancelled (124:6401). */
    RECEIPT("fxml/receipt.fxml", "Receipt · Lee Yi San Kopitiam"),

    /** Figma frame 14 "Admin log in" (124:1000). */
    STAFF_LOGIN("fxml/staff-login.fxml", "Staff login · Lee Yi San Kopitiam"),

    /** Figma frame 15 "Admin main page" (124:6572) + table drawer, frame 16 (124:8283). */
    STAFF_TABLES("fxml/staff-tables.fxml", "Tables & takeaway · Staff", true),

    /** Figma frame 17 "Admin all orders page" (124:6887). */
    STAFF_ORDERS("fxml/staff-orders.fxml", "All orders · Staff", true),

    /** Figma frames 18 + 19 "Admin payment page 1/2" (124:7217, 124:7518). */
    STAFF_PAYMENT("fxml/staff-payment.fxml", "Payment · Staff", true),

    /** Figma frame 20 "Admin stock checking" (124:7747). */
    STAFF_STOCK("fxml/staff-stock.fxml", "Stock & settings · Staff", true);

    private final String fxmlPath;
    private final String title;
    private final boolean staffOnly;

    Route(String fxmlPath, String title) {
        this(fxmlPath, title, false);
    }

    Route(String fxmlPath, String title, boolean staffOnly) {
        this.fxmlPath = fxmlPath;
        this.title = title;
        this.staffOnly = staffOnly;
    }

    /** Staff screens need a staff login first (SceneNavigator redirects to STAFF_LOGIN). */
    public boolean staffOnly() {
        return staffOnly;
    }

    public String fxmlPath() {
        return fxmlPath;
    }

    public String title() {
        return title;
    }
}
