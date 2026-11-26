package my.edu.taylors.ap.scenario.mine;

/** Persisted order (runtime/orders.json). */
public record OrderRecord(
        String orderId,
        String chatSessionId,
        String tableNumber,
        String items,
        boolean dineIn,
        long totalSen,
        boolean freeToast,
        String quoteRef,
        String status,
        String orderTime) {

    public static final String STATUS_RECEIVED = "RECEIVED";

    public OrderRecord {
        if (tableNumber == null || tableNumber.isBlank()) {
            throw new IllegalArgumentException("Customer must choose a table or TAKEAWAY first");
        }
        boolean isTakeawayTable = tableNumber.equalsIgnoreCase("TAKEAWAY");
        if (dineIn == isTakeawayTable) {
            throw new IllegalArgumentException("Dine-in/takeaway does not match table " + tableNumber);
        }
        if (quoteRef == null || quoteRef.isBlank()) {   // A5 Threats 4 & 6
            throw new IllegalArgumentException("Order must come from a confirmed quote");
        }
        if (totalSen < 0) {
            throw new IllegalArgumentException("Total cannot be negative");
        }
    }

    @Override
    public String toString() {
        return "OrderRecord{" + orderId + ", " + tableNumber + ", " + items
                + ", total=" + totalSen + " sen, " + status + "}";
    }
}