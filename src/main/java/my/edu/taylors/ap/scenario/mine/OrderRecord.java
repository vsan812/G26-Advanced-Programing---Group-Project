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
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final int MAX_TABLES = 12;


    public OrderRecord {
        if (tableNumber == null || tableNumber.isBlank()) {
            throw new IllegalArgumentException("Customer must choose a table or TAKEAWAY first");
        }
        boolean isTakeawayTable = tableNumber.equalsIgnoreCase("TAKEAWAY");
        if (dineIn == isTakeawayTable) {
            throw new IllegalArgumentException("Dine-in/takeaway does not match table " + tableNumber);
        }
        if (dineIn) {
            try {
                int tableNo = Integer.parseInt(tableNumber.trim());
                if (tableNo < 1 || tableNo > MAX_TABLES) {
                    throw new IllegalArgumentException("Table number must be between 1 and " + MAX_TABLES);
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Table number must be a valid integer between 1 and " + MAX_TABLES);
            }
        }
        if (quoteRef == null || quoteRef.isBlank()) {   // A5 Threats 4 & 6
            throw new IllegalArgumentException("Order must come from a confirmed quote");
        }
        if (totalSen < 0) {
            throw new IllegalArgumentException("Total cannot be negative");
        }
    }

    public OrderRecord withStatus(String newStatus) {
        return new OrderRecord(orderId, chatSessionId, tableNumber, items,
                dineIn, totalSen, freeToast, quoteRef, newStatus, orderTime);
    }

    @Override
    public String toString() {
        return "OrderRecord{" + orderId + ", " + tableNumber + ", " + items
                + ", total=" + totalSen + " sen, " + status + "}";
    }
}