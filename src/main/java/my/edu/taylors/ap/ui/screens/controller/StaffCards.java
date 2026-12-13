// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.Receipts;
import my.edu.taylors.ap.ui.screens.util.TimeAgo;

/** Repeated staff-side nodes: status chips, allergy boxes and the order card (frames 15–17). */
final class StaffCards {

    private StaffCards() {
    }

    /** "📋 Sent to kitchen", "🧑‍🍳 Preparing", "🥡 Ready for pickup", "✖ Cancelled". */
    static Label statusChip(SentOrder order) {
        String icon = switch (order.status()) {
            case SENT_TO_KITCHEN -> "📋 ";
            case PREPARING -> "🧑‍🍳 ";
            case READY -> order.dineIn() ? "🍽 " : "🥡 ";
            case CANCELLED -> "✖ ";
        };
        Label chip = new Label(icon + order.statusLabel());
        chip.getStyleClass().addAll("status-chip", "st-" + order.status().name().toLowerCase().replace('_', '-'));
        chip.setMinWidth(Region.USE_PREF_SIZE);
        return chip;
    }

    static Label paidChip() {
        Label chip = new Label("💰 Paid");
        chip.getStyleClass().addAll("status-chip", "st-paid");
        chip.setMinWidth(Region.USE_PREF_SIZE);
        return chip;
    }

    /** "⚠ Allergy: peanut" or "⚠ Allergy: no allergy" (frames 15–16). */
    static Label allergyBox(SentOrder order) {
        String text = order.order().allergies().isEmpty() ? "no allergy" : String.join(", ", order.order().allergies());
        Label box = new Label("⚠ Allergy: " + text);
        box.getStyleClass().add("allergy-box");
        box.setWrapText(true);
        box.setMinHeight(Region.USE_PREF_SIZE);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** Button that moves the order on in the kitchen, or {@code null} when nothing is left to do. */
    static Button kitchenButton(SentOrder order, boolean longLabel) {
        if (order.isCancelled() || order.status() == SentOrder.Status.READY) {
            return null;
        }
        boolean sent = order.status() == SentOrder.Status.SENT_TO_KITCHEN;
        String text = sent ? (longLabel ? "🧑‍🍳 Start preparing" : "🧑‍🍳 Prepare")
                : (order.dineIn() ? "🍽 Served" : "🥡 Ready");
        Button button = new Button(text);
        button.getStyleClass().add("btn-dark-sm");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> {
            try {
                AppState.get().advanceOrder(order.id());
            } catch (IllegalStateException ex) {
                Dialogs.warn("Order " + order.id(), ex.getMessage());
            }
        });
        return button;
    }

    /** "💳 Pay" → payment screen with this order's bill selected; {@code null} if nothing to pay. */
    static Button payButton(SentOrder order) {
        if (order.isCancelled() || order.isPaid()) {
            return null;
        }
        Button button = new Button("💳 Pay");
        button.getStyleClass().add("btn-soft-sm");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> openPayment(AppState.billKeyOf(order)));
        return button;
    }

    static void openPayment(String billKey) {
        AppState.get().setSelectedBillKey(billKey);
        SceneNavigator.get().replace(Route.STAFF_PAYMENT);
    }

    /** "2× Teh Tarik less sugar ...... RM5.60" */
    static HBox lineRow(CartLine line, String textClass) {
        Text name = new Text(line.quantity() + "× " + line.item().name());
        name.getStyleClass().add(textClass);
        TextFlow left = new TextFlow(name);
        if (line.hasNote()) {
            Text note = new Text(" " + line.note());
            note.getStyleClass().add("line-note-text");
            left.getChildren().add(note);
        }
        HBox.setHgrow(left, Priority.ALWAYS);
        Label amount = new Label(Money.format(line.lineTotalSen()));
        amount.getStyleClass().add("line-amount");
        amount.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(left, amount);
        row.getStyleClass().add("order-card-line");
        return row;
    }

    /**
     * Order card used in the takeaway queue (frame 15) and the table drawer (frame 16):
     * id + status, meta, lines, allergy box, total, kitchen / pay buttons, cancel countdown.
     */
    static VBox orderCard(SentOrder order, Instant now) {
        AppState state = AppState.get();
        String title = order.dineIn() ? order.id() : "🥡 " + order.id();
        Label id = new Label(title);
        id.getStyleClass().add("order-card-id");
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        HBox head = new HBox(id, push, statusChip(order));
        if (order.isPaid()) {
            head.getChildren().add(paidChip());
        }
        head.getStyleClass().add("order-card-head");
        head.setAlignment(Pos.CENTER_LEFT);

        String time = Receipts.time(order) + " · " + TimeAgo.since(order.sentAt(), now);
        String meta = order.dineIn()
                ? "🍴 Table " + order.order().tableNo() + " · " + order.order().pax() + " pax · " + time
                : "Takeaway" + (order.order().tableNo() > 0 ? " · Seated at Table " + order.order().tableNo() : "")
                + " · " + time;
        TextFlow metaFlow = new TextFlow();
        Text metaText = new Text(meta);
        metaText.getStyleClass().add("order-card-meta");
        metaFlow.getChildren().add(metaText);
        if (!order.dineIn() && !order.isCancelled()) {
            Text call = new Text(" · Call: “" + order.id() + "!”");
            call.getStyleClass().add("order-card-call");
            metaFlow.getChildren().add(call);
        }

        VBox lines = new VBox();
        lines.getStyleClass().add("order-card-lines");
        for (CartLine line : order.order().lines()) {
            lines.getChildren().add(lineRow(line, "line-name-text"));
        }

        Label total = new Label(Money.format(order.order().price().totalSen()));
        total.getStyleClass().add("order-card-total");

        HBox actions = new HBox();
        actions.getStyleClass().add("order-card-actions");
        actions.setAlignment(Pos.CENTER_LEFT);
        Button kitchen = kitchenButton(order, true);
        if (kitchen != null) {
            actions.getChildren().add(kitchen);
        }
        Button pay = payButton(order);
        if (pay != null) {
            actions.getChildren().add(pay);
        }
        long left = order.secondsLeftToCancel(now);
        if (left > 0) {
            Label cancelNote = new Label("Customer can cancel for " + left + "s");
            cancelNote.getStyleClass().add("cancel-note");
            cancelNote.setWrapText(true);
            cancelNote.setMinHeight(Region.USE_PREF_SIZE);
            actions.getChildren().add(cancelNote);
        }

        VBox card = new VBox(head, metaFlow, lines, allergyBox(order), total);
        if (!actions.getChildren().isEmpty()) {
            card.getChildren().add(actions);
        }
        card.getStyleClass().addAll("order-card", order.dineIn() ? "order-card-dine" : "order-card-takeaway");
        if (order.isCancelled()) {
            card.getStyleClass().add("order-card-cancelled");
        }
        return card;
    }

    /** Whether the order list needs a 1-second refresh (an open cancel window). */
    static boolean anyCountdown(Iterable<SentOrder> orders, Instant now) {
        for (SentOrder o : orders) {
            if (o.canCancel(now)) {
                return true;
            }
        }
        return false;
    }

    /** Used by screens to label time consistently. */
    static String timeLine(SentOrder order, Instant now) {
        return Receipts.time(order) + "\n" + TimeAgo.since(order.sentAt(), now);
    }

}
