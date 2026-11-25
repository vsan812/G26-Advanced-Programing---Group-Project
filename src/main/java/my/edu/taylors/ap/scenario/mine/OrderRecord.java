package my.edu.taylors.ap.scenario.mine;

//record the order placed by the customer
public class OrderRecord {
    private final String orderId;
    private final String chatSessionId;
    private final String tableNumber;
    private final String items;
    private final boolean dineIn;
    private final long totalSen;
    private final boolean freeToast;
    private final String quoteRef;
    private final String status;
    private final String orderTime;

    public OrderRecord (String orderId, String chatSessionId, String tableNumber, String items, boolean dineIn, long totalSen, boolean freeToast, String quoteRef, String status, String orderTime){
        this.orderId = orderId;
        this.chatSessionId = chatSessionId;
        this.tableNumber = tableNumber;
        this.items = items;
        this.dineIn = dineIn;
        this.totalSen = totalSen;
        this.freeToast = freeToast;
        this.quoteRef = quoteRef;
        this.status = status;
        this.orderTime = orderTime;

        if (tableNumber == null || tableNumber.isBlank()){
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

    public String getOrderId(){
        return orderId;
    }

    public String getChatSessionId(){
        return chatSessionId;
    }

    public String getTableNumber(){
        return tableNumber;
    }

    public String getItems(){
        return items;
    }

    public boolean isDineIn(){
        return dineIn;
    }

    public long getTotalSen(){
        return totalSen;
    }

    public boolean isFreeToast(){
        return freeToast;
    }

    public String getQuoteRef(){
        return quoteRef;
    }

    public String getStatus(){
        return status;
    }

    public String getOrderTime(){
        return orderTime;
    }

    @Override
    public String toString() {
        return "OrderRecord{" + orderId + ", " + tableNumber + ", " + items
                + ", total=" + totalSen + " sen, " + status + "}";
    }
}
