// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.scenario.mine.CounterSale;
import my.edu.taylors.ap.ui.screens.model.Bill;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.Payment;
import my.edu.taylors.ap.ui.screens.model.PaymentMethod;
import my.edu.taylors.ap.ui.screens.model.PriceBreakdown;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.Pricing;
import my.edu.taylors.ap.ui.screens.util.Receipts;
import my.edu.taylors.ap.ui.screens.util.TimeAgo;
import my.edu.taylors.ap.ui.screens.util.TraceWindow;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/**
 * Figma frames 18–19 – collect a bill: pick it, choose the method, type the cash received
 * (validated, change worked out in sen), confirm; then "Payment received" with Clear table / Next bill.
 */
public class StaffPaymentController {

    private static final double SIDE_BY_SIDE_MIN = 760;
    private static final double BILLS_WIDTH = 378;

    @FXML private VBox staffPaymentRoot;
    @FXML private HBox topBar;
    @FXML private TopBarController topBarController;
    @FXML private VBox staffMenu;
    @FXML private StaffMenuController staffMenuController;
    @FXML private HBox staffStats;
    @FXML private ScrollPane staffScroll;
    @FXML private FlowPane paymentContent;
    @FXML private VBox billsCard;
    @FXML private Label billsCount;
    @FXML private VBox billsList;
    @FXML private Label noBillsLabel;
    @FXML private Label collectedTotal;
    @FXML private Label noPaymentsLabel;
    @FXML private FlowPane methodTotals;
    @FXML private VBox receiptsList;
    @FXML private VBox detailCard;
    @FXML private VBox billPane;
    @FXML private Label billKind;
    @FXML private Label billTitle;
    @FXML private Label billPax;
    @FXML private Label billOrderIds;
    @FXML private Label kitchenWarning;
    @FXML private VBox billLines;
    @FXML private Label subtotalLabel;
    @FXML private Label serviceName;
    @FXML private Label serviceLabel;
    @FXML private Label roundingLabel;
    @FXML private Label totalLabel;
    @FXML private HBox jarRow;
    @FXML private Label jarPriceLabel;
    @FXML private Label jarQtyLabel;
    @FXML private Button jarMinusButton;
    @FXML private Button jarPlusButton;
    @FXML private Button jarRemoveButton;
    @FXML private HBox methodRow;
    @FXML private ToggleButton cashMethod;
    @FXML private ToggleButton cardMethod;
    @FXML private ToggleButton duitNowMethod;
    @FXML private ToggleButton tngMethod;
    @FXML private VBox cashPanel;
    @FXML private TextField cashField;
    @FXML private FlowPane quickCash;
    @FXML private Button exactButton;
    @FXML private Button cash10Button;
    @FXML private Button cash50Button;
    @FXML private Button cash100Button;
    @FXML private HBox changeBox;
    @FXML private Label changeLabel;
    @FXML private Label cashError;
    @FXML private Label otherMethodNote;
    @FXML private Button confirmButton;
    @FXML private Button cancelBillButton;
    @FXML private VBox donePane;
    @FXML private Label doneSub;
    @FXML private VBox paidReceipt;
    @FXML private HBox receiptScriptHolder;
    @FXML private Label receiptNoLabel;
    @FXML private VBox receiptRows;
    @FXML private Label paidTotalLabel;
    @FXML private Button clearTableButton;
    @FXML private Button nextBillButton;
    @FXML private VBox emptyPane;

    private final AppState state = AppState.get();
    private final ToggleGroup methodGroup = new ToggleGroup();
    private Bill bill;
    private Payment lastPayment;
    private int lastPaidTable;
    /** The bill that was just paid, so the receipt can list its items. */
    private Bill lastPaidBill;

    @FXML
    private void initialize() {
        topBarController.showLogout(true);
        staffMenuController.setActive(Route.STAFF_PAYMENT);
        for (ToggleButton tile : List.of(cashMethod, cardMethod, duitNowMethod, tngMethod)) {
            tile.setToggleGroup(methodGroup);
        }
        cashMethod.setSelected(true);
        receiptScriptHolder.getChildren().add(
                Images.viewOrText("receipt-script.png", 206, 33, "Lee Yi San Kopitiam", "receipt-script-fallback"));
        cashField.textProperty().addListener((obs, o, n) -> updateChange());

        String wanted = state.getSelectedBillKey();
        List<Bill> bills = state.billsToCollect();
        bill = wanted == null ? null : state.findBill(wanted).orElse(null);
        if (bill == null && !bills.isEmpty()) {
            bill = bills.get(0);
        }
        refreshLeft();
        showBill();
        state.addOrderListener(this::onOrdersChanged);
        staffScroll.widthProperty().addListener((obs, o, n) -> relayout());
        // The real width of the content (without the vertical scroll bar) decides side by side or stacked.
        paymentContent.widthProperty().addListener((obs, o, n) -> relayout());
    }

    // ---- handlers -----------------------------------------------------------------

    @FXML
    private void onMethod(ActionEvent event) {
        if (methodGroup.getSelectedToggle() == null) {
            cashMethod.setSelected(true);
        }
        showMethod();
    }

    @FXML
    private void onCashTyped(ActionEvent event) {
        updateChange();
    }

    @FXML
    private void onQuickCash(ActionEvent event) {
        if (bill == null) {
            return;
        }
        Object source = event.getSource();
        long amount;
        if (source == exactButton) {
            amount = bill.price().totalSen();
        } else if (source == cash10Button) {
            amount = 1000;
        } else if (source == cash50Button) {
            amount = 5000;
        } else {
            amount = 10000;
        }
        cashField.setText(Money.amount(amount));
        updateChange();
    }

    @FXML
    private void onConfirm(ActionEvent event) {
        if (bill == null) {
            return;
        }
        PaymentMethod method = selectedMethod();
        long cash = 0;
        if (method == PaymentMethod.CASH) {
            try {
                cash = Money.parseSen(cashField.getText());
            } catch (NumberFormatException e) {
                showCashError(e.getMessage());
                return;
            }
        }
        // Remember the bill BEFORE paying: payBill fires the order listeners, and onOrdersChanged then moves
        // "bill" on to the next table, which made the button say "Clear Table 9" after paying Table 5.
        Bill paid = bill;
        int paidTable = paid.dineIn() ? paid.tableNo() : 0;
        try {
            lastPayment = state.payBill(paid.key(), method, cash, Instant.now());
            lastPaidBill = paid;
            lastPaidTable = paidTable;
            state.setSelectedBillKey(null);
            showDone();
        } catch (IllegalArgumentException | IllegalStateException e) {
            Dialogs.warn("Payment not taken", e.getMessage());
        }
    }

    // ---- counter kaya jars (staff only: this screen is behind the staff login) ----------

    @FXML
    private void onJarPlus(ActionEvent event) {
        if (bill != null) {
            changeJars(bill.kayaJars() + 1);
        }
    }

    @FXML
    private void onJarMinus(ActionEvent event) {
        if (bill != null) {
            changeJars(bill.kayaJars() - 1);
        }
    }

    @FXML
    private void onJarRemove(ActionEvent event) {
        changeJars(0);
    }

    /** Sets the jars on the shown bill; the totals come from Bill.price() (CounterSale + the orders' K3/K4). */
    private void changeJars(int quantity) {
        if (bill == null || lastPayment != null) {
            return;                                   // nothing to add to, or the bill is already paid
        }
        try {
            Bill updated = state.setKayaJars(bill.key(), quantity);
            // trace: the staff action only (bill title, quantity, amount) - never any customer data
            TraceWindow.note("staff.counter_item", "by", "staff", "item", "kaya_jar", "bill", updated.title(),
                    "quantity", String.valueOf(quantity), "lineSen", String.valueOf(updated.jars().totalSen()));
            bill = updated;
            showBill();
            refreshLeft();
        } catch (IllegalArgumentException | IllegalStateException e) {
            Dialogs.warn("Kaya jar", e.getMessage());
        }
    }

    /** "2× Kaya jar 300 g (counter)   RM30.00" in the bill lines. */
    private static HBox jarLine(CounterSale.Jars jars) {
        javafx.scene.text.Text name = new javafx.scene.text.Text(jars.quantity() + "× " + CounterSale.KAYA_JAR_NAME);
        name.getStyleClass().add("bill-line-text");
        javafx.scene.text.TextFlow left = new javafx.scene.text.TextFlow(name);
        HBox.setHgrow(left, Priority.ALWAYS);
        Label amount = new Label(Money.format(jars.subtotalSen()));
        amount.getStyleClass().add("line-amount");
        amount.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(left, amount);
        row.getStyleClass().add("order-card-line");
        return row;
    }

    @FXML
    private void onCancelBill(ActionEvent event) {
        if (bill == null) {
            return;
        }
        Bill target = bill;
        ButtonType yes = new ButtonType("Cancel order", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Keep", ButtonBar.ButtonData.CANCEL_CLOSE);
        var answer = Dialogs.ask("Cancel " + target.title(),
                "Cancel all unpaid orders in this bill (" + String.join(", ", target.orderIds())
                        + ")? The customer will need a new order with the correct items.", yes, no);
        if (answer.isEmpty() || answer.get() != yes) {
            return;
        }
        try {
            for (var order : new java.util.ArrayList<>(target.orders())) {
                if (!order.isCancelled() && !order.isPaid()) {
                    state.staffCancelOrder(order.id());
                }
            }
        } catch (RuntimeException e) {
            Dialogs.warn("Cannot cancel", e.getMessage());
        }
    }

    @FXML
    private void onClearTable(ActionEvent event) {
        if (lastPaidTable == 0) {
            return;
        }
        try {
            state.clearTable(lastPaidTable);
            clearTableButton.setDisable(true);
            clearTableButton.setText("✓ Table " + lastPaidTable + " cleared");
        } catch (IllegalStateException e) {
            Dialogs.warn("Clear table", e.getMessage());
        }
    }

    @FXML
    private void onNextBill(ActionEvent event) {
        List<Bill> bills = state.billsToCollect();
        bill = bills.isEmpty() ? null : bills.get(0);
        lastPayment = null;
        showBill();
        refreshLeft();
    }

    // ---- rendering ----------------------------------------------------------------

    private void onOrdersChanged() {
        refreshLeft();
        if (lastPayment == null) {
            // The shown bill may have changed (new order, cancelled order, paid elsewhere).
            String key = bill == null ? null : bill.key();
            List<Bill> bills = state.billsToCollect();
            bill = key == null ? null : state.findBill(key).orElse(null);
            if (bill == null && !bills.isEmpty()) {
                bill = bills.get(0);
            }
            showBill();
        }
    }

    private void refreshLeft() {
        Instant now = Instant.now();
        List<Bill> bills = state.billsToCollect();
        billsCount.setText(String.valueOf(bills.size()));
        billsList.getChildren().clear();
        for (Bill b : bills) {
            billsList.getChildren().add(billButton(b, now));
        }
        noBillsLabel.setVisible(bills.isEmpty());
        noBillsLabel.setManaged(bills.isEmpty());

        List<Payment> payments = state.getPayments();
        collectedTotal.setText(Money.format(state.paidTodaySen()));
        noPaymentsLabel.setVisible(payments.isEmpty());
        noPaymentsLabel.setManaged(payments.isEmpty());
        Map<PaymentMethod, Long> byMethod = new LinkedHashMap<>();
        for (Payment p : payments) {
            byMethod.merge(p.method(), p.amountSen(), Long::sum);
        }
        methodTotals.getChildren().clear();
        for (Map.Entry<PaymentMethod, Long> e : byMethod.entrySet()) {
            Label chip = new Label(e.getKey().icon() + " " + e.getKey().label() + "  " + Money.format(e.getValue()));
            chip.getStyleClass().add("method-chip");
            methodTotals.getChildren().add(chip);
        }
        receiptsList.getChildren().clear();
        for (int i = payments.size() - 1; i >= 0; i--) {
            receiptsList.getChildren().add(receiptRow(payments.get(i)));
        }
        relayout();
    }

    private Button billButton(Bill b, Instant now) {
        Label icon = new Label(b.dineIn() ? "🍴" : "🥡");
        icon.getStyleClass().add("bill-icon");
        icon.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Label title = new Label(b.title());
        title.getStyleClass().add("bill-item-title");
        SentOrder first = b.orders().get(0);
        String sub = b.orders().size() + (b.orders().size() == 1 ? " order · " : " orders · ")
                + b.itemCount() + (b.itemCount() == 1 ? " item · " : " items · ")
                + TimeAgo.since(first.sentAt(), now) + (b.anyInKitchen() ? " · in kitchen" : "");
        Label subLabel = new Label(sub);
        subLabel.getStyleClass().add("bill-item-sub");
        subLabel.setWrapText(true);
        subLabel.setMinHeight(Region.USE_PREF_SIZE);
        VBox text = new VBox(title, subLabel);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label amount = new Label(Money.format(b.price().totalSen()));
        amount.getStyleClass().add("bill-item-amount");
        amount.setMinWidth(Region.USE_PREF_SIZE);
        HBox content = new HBox(icon, text, amount);
        content.getStyleClass().add("bill-item-content");
        content.setAlignment(Pos.CENTER_LEFT);

        Button button = new Button();
        button.setGraphic(content);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.getStyleClass().add("bill-item");
        if (bill != null && bill.key().equals(b.key()) && lastPayment == null) {
            button.getStyleClass().add("selected");
        }
        button.setMaxWidth(Double.MAX_VALUE);
        // Fixed height: a wrapping label inside a button otherwise stretches the tile very tall.
        button.setMinHeight(74);
        button.setPrefHeight(74);
        button.setMaxHeight(74);
        content.prefWidthProperty().bind(button.widthProperty().subtract(30));
        button.setOnAction(e -> {
            bill = b;
            lastPayment = null;
            showBill();
            refreshLeft();
        });
        return button;
    }

    private VBox receiptRow(Payment p) {
        Label head = new Label(p.receiptNo() + " · " + p.billTitle());
        head.getStyleClass().add("receipt-row-head");
        Label amount = new Label(Money.format(p.amountSen()));
        amount.getStyleClass().add("receipt-row-amount");
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        HBox top = new HBox(head, push, amount);
        top.setAlignment(Pos.CENTER_LEFT);
        Label sub = new Label(Receipts.TIME.format(p.paidAt()).replace("AM", "am").replace("PM", "pm")
                + " · " + p.method().icon() + " " + p.method().label());
        sub.getStyleClass().add("receipt-row-sub");
        Label view = new Label("View ›");
        view.getStyleClass().add("receipt-row-view");
        Region subPush = new Region();
        HBox.setHgrow(subPush, Priority.ALWAYS);
        HBox subRow = new HBox(sub, subPush, view);
        subRow.setAlignment(Pos.CENTER_LEFT);
        VBox row = new VBox(top, subRow);
        row.getStyleClass().add("receipt-row");
        row.setOnMouseClicked(e -> showReceipt(p));      // staff can look at any receipt again
        return row;
    }

    /** Full receipt of a collected bill: payment details plus every order on it. */
    private void showReceipt(Payment p) {
        StringBuilder sb = new StringBuilder();
        sb.append("Receipt ").append(p.receiptNo()).append(" · ").append(p.billTitle()).append('\n')
                .append("Paid ").append(Receipts.TIME.format(p.paidAt()).replace("AM", "am").replace("PM", "pm"))
                .append(" · ").append(p.method().icon()).append(' ').append(p.method().label()).append('\n');
        if (p.method() == PaymentMethod.CASH) {
            sb.append("Cash received ").append(Money.format(p.cashReceivedSen()))
                    .append(" · Change ").append(Money.format(p.changeSen())).append('\n');
        }
        sb.append("Amount collected ").append(Money.format(p.amountSen())).append("\n");
        if (p.kayaJars() > 0) {
            sb.append("Includes ").append(p.kayaJars()).append("× ").append(CounterSale.KAYA_JAR_NAME)
                    .append(" ").append(Money.format(p.kayaJarSen())).append(" (counter sale)\n");
        }
        for (String orderId : p.orderIds()) {
            sb.append("\n----------------------------------------\n");
            sb.append(state.findSentOrder(orderId).map(Receipts::text).orElse("Order " + orderId));
        }
        javafx.scene.control.TextArea area = new javafx.scene.control.TextArea(sb.toString());
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefSize(460, 420);
        javafx.scene.control.ButtonType copy = new javafx.scene.control.ButtonType("Copy text",
                javafx.scene.control.ButtonBar.ButtonData.LEFT);
        javafx.scene.control.ButtonType close = new javafx.scene.control.ButtonType("Close",
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("Receipt " + p.receiptNo());
        dialog.getDialogPane().setContent(area);
        dialog.getDialogPane().getButtonTypes().setAll(copy, close);
        Dialogs.style(dialog.getDialogPane());
        dialog.showAndWait().filter(b -> b == copy).ifPresent(b -> {
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putString(sb.toString());
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
        });
    }

    private void showBill() {
        boolean hasBill = bill != null;
        show(billPane, hasBill);
        show(donePane, false);
        show(emptyPane, !hasBill);
        if (!hasBill) {
            return;
        }
        billKind.setText(bill.dineIn() ? "Dine-in bill" : "Takeaway bill");
        billTitle.setText(bill.dineIn() ? "🍴 Table " + bill.tableNo() : "🥡 " + bill.title());
        billPax.setText(bill.dineIn() ? " · " + bill.pax() + " pax" : "");
        billOrderIds.setText(String.join(", ", bill.orderIds()));
        show(kitchenWarning, bill.anyInKitchen());

        billLines.getChildren().clear();
        for (CartLine line : bill.lines()) {
            billLines.getChildren().add(StaffCards.lineRow(line, "bill-line-text"));
        }
        CounterSale.Jars jars = bill.jars();
        if (jars.quantity() > 0) {
            billLines.getChildren().add(jarLine(jars));
        }
        jarQtyLabel.setText(String.valueOf(jars.quantity()));
        jarPriceLabel.setText(Money.format(CounterSale.KAYA_JAR_PRICE_SEN) + " each · max "
                + CounterSale.MAX_JARS_PER_BILL + " · no service charge");
        jarMinusButton.setDisable(jars.quantity() <= 0);
        jarPlusButton.setDisable(jars.quantity() >= CounterSale.MAX_JARS_PER_BILL);
        show(jarRemoveButton, jars.quantity() > 0);
        PriceBreakdown price = bill.price();
        subtotalLabel.setText(Money.format(price.subtotalSen()));
        serviceName.setText(Pricing.feeLabel(bill.dineIn()));
        serviceLabel.setText(Money.format(price.serviceChargeSen()));
        roundingLabel.setText(Money.format(price.roundingSen()));
        totalLabel.setText(Money.format(price.totalSen()));
        confirmButton.setText("✅ Confirm payment · " + Money.format(price.totalSen()));

        long total = price.totalSen();
        cardMethod.setDisable(total < PaymentMethod.CARD_MIN_SEN);
        if (cardMethod.isSelected() && cardMethod.isDisabled()) {
            cashMethod.setSelected(true);
        }
        cash10Button.setDisable(1000 < total);
        cash50Button.setDisable(5000 < total);
        cash100Button.setDisable(10000 < total);
        long suggested = total <= 1000 ? 1000 : total <= 5000 ? 5000 : total <= 10000 ? 10000 : total;
        cashField.setText(Money.amount(suggested));
        showMethod();
    }

    private void showMethod() {
        PaymentMethod method = selectedMethod();
        boolean cash = method == PaymentMethod.CASH;
        show(cashPanel, cash);
        show(otherMethodNote, !cash);
        otherMethodNote.setText(switch (method) {
            case CARD -> "💳 Tap or insert the card on the terminal, then confirm here.";
            case DUITNOW_QR -> "📱 Ask the customer to scan the DuitNow QR at the counter. Confirm when the payment shows as received.";
            case TOUCH_N_GO -> "🔵 Ask the customer to scan the Touch 'n Go QR. Confirm when the payment shows as received.";
            case CASH -> "";
        });
        updateChange();
    }

    /** Works out the change in sen; invalid or too-little cash disables Confirm with a message. */
    private void updateChange() {
        if (bill == null) {
            return;
        }
        if (selectedMethod() != PaymentMethod.CASH) {
            hideCashError();
            confirmButton.setDisable(false);
            return;
        }
        long total = bill.price().totalSen();
        try {
            long received = Money.parseSen(cashField.getText());
            if (received < total) {
                changeLabel.setText("—");
                showCashError("Cash received is less than " + Money.format(total) + ".");
                confirmButton.setDisable(true);
                return;
            }
            changeLabel.setText(Money.format(received - total));
            hideCashError();
            confirmButton.setDisable(false);
        } catch (NumberFormatException e) {
            changeLabel.setText("—");
            showCashError(e.getMessage());
            confirmButton.setDisable(true);
        }
    }

    private void showDone() {
        show(billPane, false);
        show(emptyPane, false);
        show(donePane, true);
        Payment p = lastPayment;
        doneSub.setText(p.billTitle() + " · " + Receipts.TIME.format(p.paidAt()).replace("AM", "am").replace("PM", "pm"));
        receiptNoLabel.setText("Receipt " + p.receiptNo());
        receiptRows.getChildren().clear();
        receiptRows.getChildren().add(receiptLine("Orders", String.join(", ", p.orderIds())));
        if (lastPaidBill != null) {
            // the items, then the money lines, like the order summary
            for (CartLine line : lastPaidBill.lines()) {
                receiptRows.getChildren().add(receiptLine(line.quantity() + "× " + line.item().name()
                        + (line.hasNote() ? " (" + line.note() + ")" : ""), Money.format(line.lineTotalSen())));
            }
            CounterSale.Jars jars = lastPaidBill.jars();
            if (jars.quantity() > 0) {
                receiptRows.getChildren().add(receiptLine(jars.quantity() + "× " + CounterSale.KAYA_JAR_NAME,
                        Money.format(jars.subtotalSen())));
            }
            PriceBreakdown price = lastPaidBill.price();
            receiptRows.getChildren().add(receiptLine("Subtotal", Money.format(price.subtotalSen())));
            if (price.serviceChargeSen() != 0) {
                receiptRows.getChildren().add(receiptLine(lastPaidBill.dineIn() ? "Service charge (8%)" : "Container fee",
                        Money.format(price.serviceChargeSen())));
            }
            if (price.roundingSen() != 0) {
                receiptRows.getChildren().add(receiptLine("Rounding", Money.format(price.roundingSen())));
            }
        }
        receiptRows.getChildren().add(receiptLine("Paid by", p.method().icon() + " " + p.method().label()));
        if (p.method() == PaymentMethod.CASH) {
            receiptRows.getChildren().add(receiptLine("Cash received", Money.format(p.cashReceivedSen())));
            receiptRows.getChildren().add(receiptLine("Change", Money.format(p.changeSen())));
        }
        paidTotalLabel.setText(Money.format(p.amountSen()));
        boolean dine = lastPaidTable > 0;
        clearTableButton.setDisable(false);
        clearTableButton.setText("✓ Clear Table " + lastPaidTable);
        show(clearTableButton, dine);
        nextBillButton.setDisable(state.billsToCollect().isEmpty());
        refreshLeft();
    }

    private static HBox receiptLine(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("rr-label");
        Label v = new Label(value);
        v.getStyleClass().add("rr-value");
        v.setWrapText(true);
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        HBox row = new HBox(l, push, v);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private PaymentMethod selectedMethod() {
        if (cardMethod.isSelected()) {
            return PaymentMethod.CARD;
        }
        if (duitNowMethod.isSelected()) {
            return PaymentMethod.DUITNOW_QR;
        }
        if (tngMethod.isSelected()) {
            return PaymentMethod.TOUCH_N_GO;
        }
        return PaymentMethod.CASH;
    }

    private void showCashError(String message) {
        cashError.setText(message);
        show(cashError, true);
    }

    private void hideCashError() {
        show(cashError, false);
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /** Figma: bills 378 + detail 730 side by side; stacked when narrow. */
    private void relayout() {
        double width = paymentContent.getWidth() > 0
                ? Math.floor(paymentContent.getWidth() - paymentContent.getInsets().getLeft()
                        - paymentContent.getInsets().getRight()) - 1
                : staffScroll.getWidth() - 24;       // before the first layout pass
        if (width <= 0) {
            return;
        }
        double gap = paymentContent.getHgap();
        boolean sideBySide = width >= SIDE_BY_SIDE_MIN;
        double left = sideBySide ? Math.min(BILLS_WIDTH, Math.max(300, Math.floor(width * 0.34))) : width;
        double right = sideBySide ? Math.floor(width - gap - left) : width;
        billsCard.setPrefWidth(left);
        billsCard.setMaxWidth(left);
        detailCard.setPrefWidth(right);
        detailCard.setMaxWidth(right);
        paymentContent.setPrefWrapLength(width);
    }
}
