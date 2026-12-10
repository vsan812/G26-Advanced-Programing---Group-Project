// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.DiningTable;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.model.TableSession;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.TimeAgo;

/** Figma frame 16 – table detail drawer: orders, kitchen/pay buttons, total due, Take payment, Clear table. */
public class TableDrawerController {

    @FXML private HBox drawerLayer;
    @FXML private Region dimArea;
    @FXML private VBox drawer;
    @FXML private Label drawerTitle;
    @FXML private Label drawerSub;
    @FXML private Button closeButton;
    @FXML private ScrollPane drawerScroll;
    @FXML private FlowPane drawerChips;
    @FXML private VBox drawerOrders;
    @FXML private Label cancelledNote;
    @FXML private Label drawerEmpty;
    @FXML private Label dueLabel;
    @FXML private Button takePaymentButton;
    @FXML private Button clearTableButton;

    private final AppState state = AppState.get();
    private int tableNo;

    /** Opens the drawer for {@code tableNo}. */
    public void open(int number) {
        tableNo = number;
        drawerLayer.setVisible(true);
        drawerScroll.setVvalue(0);
        refresh();
    }

    /** Rebuilds the content if the drawer is open (called by the dashboard on every change). */
    public void refresh() {
        if (!drawerLayer.isVisible() || tableNo == 0) {
            return;
        }
        Instant now = Instant.now();
        DiningTable table = state.findTable(tableNo).orElse(null);
        if (table == null) {
            close();
            return;
        }
        TableSession session = state.getSession(tableNo).orElse(null);
        drawerTitle.setText("Table " + tableNo);
        drawerSub.setText(table.getSeats() + " seats" + (session == null ? "" : " · " + session.label()));

        drawerChips.getChildren().clear();
        String status = state.tableStatus(tableNo);
        Label statusChip = new Label(status);
        statusChip.getStyleClass().addAll("drawer-status", "ds-" + status.toLowerCase().replace(' ', '-'));
        drawerChips.getChildren().add(statusChip);
        if (session != null) {
            drawerChips.getChildren().add(chip("👥 " + session.pax() + " pax"));
            drawerChips.getChildren().add(chip("⏱ seated " + TimeAgo.since(session.seatedAt(), now)));
        }

        drawerOrders.getChildren().clear();
        List<String> cancelled = new ArrayList<>();
        for (SentOrder o : state.ordersForTable(tableNo)) {
            if (o.isCancelled()) {
                cancelled.add(o.id());
            } else {
                drawerOrders.getChildren().add(StaffCards.orderCard(o, now));
            }
        }
        boolean hasCancelled = !cancelled.isEmpty();
        cancelledNote.setText("✖ " + cancelled.size() + " cancelled order(s): " + String.join(", ", cancelled));
        cancelledNote.setVisible(hasCancelled);
        cancelledNote.setManaged(hasCancelled);

        boolean empty = drawerOrders.getChildren().isEmpty();
        boolean heldByOldOrder = session == null && !table.isFree();
        drawerEmpty.setText(heldByOldOrder
                ? "No party is seated, but an open order from before keeps this table busy. Press Clear table to free it."
                : session == null
                ? "This table is free. It shows as seated when customers press \"Start ordering\" at table " + tableNo + "."
                : "Seated – no orders sent yet.");
        drawerEmpty.setVisible(empty);
        drawerEmpty.setManaged(empty);

        long due = state.tableDueSen(tableNo);
        dueLabel.setText(Money.format(due));
        takePaymentButton.setDisable(due == 0);
        clearTableButton.setDisable(session == null && table.isFree());
    }

    @FXML
    private void onClose(ActionEvent event) {
        close();
    }

    @FXML
    private void onDimClicked(MouseEvent event) {
        close();
    }

    @FXML
    private void onTakePayment(ActionEvent event) {
        if (state.tableDueSen(tableNo) > 0) {
            StaffCards.openPayment("T" + tableNo);
        }
    }

    @FXML
    private void onClearTable(ActionEvent event) {
        long due = state.tableDueSen(tableNo);
        if (due > 0) {
            ButtonType pay = new ButtonType("Take payment", ButtonBar.ButtonData.OK_DONE);
            ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
            Optional<ButtonType> answer = Dialogs.ask("Table " + tableNo + " has not paid",
                    "There is still " + Money.format(due) + " to collect. Take payment before clearing the table.",
                    pay, cancel);
            if (answer.isPresent() && answer.get() == pay) {
                StaffCards.openPayment("T" + tableNo);
            }
            return;
        }
        ButtonType clear = new ButtonType("Clear table", ButtonBar.ButtonData.OK_DONE);
        ButtonType keep = new ButtonType("Keep", ButtonBar.ButtonData.CANCEL_CLOSE);
        Optional<ButtonType> answer = Dialogs.ask("Clear table " + tableNo + "?",
                "The table becomes free for the next customers.", clear, keep);
        if (answer.isPresent() && answer.get() == clear) {
            try {
                state.clearTable(tableNo);
                close();
            } catch (IllegalStateException e) {
                Dialogs.warn("Clear table", e.getMessage());
            }
        }
    }

    private void close() {
        drawerLayer.setVisible(false);
        tableNo = 0;
    }

    private static Label chip(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("drawer-chip");
        return label;
    }
}
