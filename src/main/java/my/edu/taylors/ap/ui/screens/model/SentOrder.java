// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.time.Duration;
import java.time.Instant;

/**
 * An order that was sent to the kitchen.
 * Kitchen flow: SENT_TO_KITCHEN → PREPARING → READY (staff, frames 15–17);
 * the customer can cancel only while it is SENT_TO_KITCHEN and inside the cancel window.
 * Payment is tracked separately ({@link #isPaid()}), because Figma allows paying before the food is ready.
 */
public final class SentOrder {

    public enum Status {
        SENT_TO_KITCHEN,
        PREPARING,
        READY,
        CANCELLED
    }

    private final OrderDraft order;
    private final Instant sentAt;
    private final Instant cancelDeadline;
    private Status status = Status.SENT_TO_KITCHEN;
    private String paymentReceiptNo;
    /** Chat session of the customer who sent it (so a customer only sees their own orders). */
    private String owner = "";

    /** True when staff cancelled it (not the customer). Not saved, so after a restart it shows as a normal cancel. */
    private boolean cancelledByStaff;

    public SentOrder(OrderDraft order, Instant sentAt, Duration cancelWindow) {
        if (order.orderId().isEmpty()) {
            throw new IllegalArgumentException("A sent order needs an id");
        }
        this.order = order;
        this.sentAt = sentAt;
        this.cancelDeadline = sentAt.plus(cancelWindow);
    }

    public String owner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner == null ? "" : owner;
    }

    public OrderDraft order() {
        return order;
    }

    public String id() {
        return order.orderId();
    }

    public boolean dineIn() {
        return order.dineIn();
    }

    public Instant sentAt() {
        return sentAt;
    }

    public Instant cancelDeadline() {
        return cancelDeadline;
    }

    public Status status() {
        return status;
    }

    public boolean isCancelled() {
        return status == Status.CANCELLED;
    }

    public boolean isInKitchen() {
        return status == Status.SENT_TO_KITCHEN || status == Status.PREPARING;
    }

    public boolean isPaid() {
        return paymentReceiptNo != null;
    }

    public String paymentReceiptNo() {
        return paymentReceiptNo;
    }

    /** Customer-facing / staff label, e.g. "Sent to kitchen", "Ready for pickup". */
    public String statusLabel() {
        return switch (status) {
            case SENT_TO_KITCHEN -> "Sent to kitchen";
            case PREPARING -> "Preparing";
            case READY -> order.dineIn() ? "Served" : "Ready for pickup";
            case CANCELLED -> "Cancelled";
        };
    }

    /** Whole seconds left to cancel at {@code now}; 0 when it can no longer be cancelled. */
    public long secondsLeftToCancel(Instant now) {
        if (status != Status.SENT_TO_KITCHEN || isPaid()) {
            return 0;
        }
        long millis = Duration.between(now, cancelDeadline).toMillis();
        return millis <= 0 ? 0 : (millis + 999) / 1000;
    }

    public boolean canCancel(Instant now) {
        return secondsLeftToCancel(now) > 0;
    }

    /** "3 · RM8.00 · Sent to kitchen" (as in the Sent orders list). */
    public String summaryLine(String formattedTotal) {
        return order.itemCount() + " · " + formattedTotal + " · " + statusLabel() + (isPaid() ? " · Paid" : "");
    }

    /** Customer cancels inside the window. */
    public void cancel(Instant now) {
        if (!canCancel(now)) {
            throw new IllegalStateException("Order " + id() + " can no longer be cancelled");
        }
        status = Status.CANCELLED;
    }

    /** Cancelled elsewhere (for example by the AI in chat): just show it as cancelled. */
    public void markCancelled() {
        status = Status.CANCELLED;
    }

    public boolean isCancelledByStaff() {
        return cancelledByStaff;
    }

    /** Staff cancels the whole order (for example a wrong item). Not allowed once paid or already cancelled. */
    public void staffCancel() {
        if (isCancelled()) {
            throw new IllegalStateException("Order " + id() + " is already cancelled");
        }
        if (isPaid()) {
            throw new IllegalStateException("Order " + id() + " is already paid and cannot be cancelled");
        }
        status = Status.CANCELLED;
        cancelledByStaff = true;
    }

    /** Staff: "Start preparing" / "Mark ready". */
    public void advanceKitchenStatus() {
        status = switch (status) {
            case SENT_TO_KITCHEN -> Status.PREPARING;
            case PREPARING -> Status.READY;
            case READY, CANCELLED -> throw new IllegalStateException("Order " + id() + " is already " + statusLabel());
        };
    }

    /** Called when its bill is paid. */
    public void markPaid(String receiptNo) {
        if (isCancelled()) {
            throw new IllegalStateException("Cancelled order " + id() + " cannot be paid");
        }
        if (isPaid()) {
            throw new IllegalStateException("Order " + id() + " is already paid");
        }
        this.paymentReceiptNo = receiptNo;
    }
}
