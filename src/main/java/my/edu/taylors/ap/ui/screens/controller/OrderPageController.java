// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.controller;

import java.util.List;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.model.OrderDraft;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.Receipts;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/**
 * Figma frame 7 – "Your order": lines with − qty + and a note, order summary and
 * "Confirm order", which starts the chat confirmation (frames 8–10).
 */
public class OrderPageController {

    /** Below this content width the summary card moves under the order lines. */
    private static final double SIDE_BY_SIDE_MIN = 760;
    private static final double SUMMARY_WIDTH = 360;
    private static final double ORDER_MAX_WIDTH = 720;
    private static final int MAX_NOTE_LENGTH = 60;

    @FXML private VBox orderRoot;
    @FXML private HBox orderBody;
    @FXML private VBox orderColumn;
    @FXML private HBox orderTabs;
    @FXML private OrderTabsController orderTabsController;
    @FXML private ScrollPane orderScroll;
    @FXML private FlowPane orderContent;
    @FXML private VBox yourOrderBox;
    @FXML private Label countPill;
    @FXML private HBox orderTypeSeg;
    @FXML private ToggleButton dineInToggle;
    @FXML private ToggleButton takeawayToggle;
    @FXML private VBox linesCard;
    @FXML private VBox linesBox;
    @FXML private VBox emptyState;
    @FXML private Button askAiButton;
    @FXML private VBox sentSection;
    @FXML private VBox sentList;
    @FXML private Button changeTableButton;
    @FXML private Button takeawayToTableButton;
    @FXML private VBox summaryCard;
    @FXML private Label subtotalLabel;
    @FXML private Label serviceNameLabel;
    @FXML private Label ruleLabel;
    @FXML private Label serviceLabel;
    @FXML private Label roundingLabel;
    @FXML private Label totalLabel;
    @FXML private Button confirmButton;
    @FXML private VBox promoBox;
    @FXML private VBox chatPanel;
    @FXML private ChatPanelController chatPanelController;

    private final AppState state = AppState.get();
    private final ToggleGroup orderTypeGroup = new ToggleGroup();
    /** True while a note is saved, so the line rows are not rebuilt under the customer's cursor. */
    private boolean savingNote;

    @FXML
    private void initialize() {
        orderTabsController.setActive(Route.ORDER_PAGE);
        chatPanel.prefWidthProperty().bind(
                Responsive.fractionClamped(orderRoot.widthProperty(), 0.33, 330, 470));
        chatPanel.setMinWidth(300);
        chatPanel.setMaxWidth(470);

        dineInToggle.setToggleGroup(orderTypeGroup);
        takeawayToggle.setToggleGroup(orderTypeGroup);
        showOrderType();

        refresh();
        state.addCartListener(this::refresh);
        state.addOrderListener(this::refresh);
        orderScroll.widthProperty().addListener((obs, o, n) -> relayout());
    }

    // ---- handlers -----------------------------------------------------------------

    @FXML
    private void onDineInSelected(ActionEvent event) {
        if (state.getSelectedTable().isEmpty()) {
            showOrderType();
            Dialogs.info("Choose a table", "Pick your table first – the number is on the table stand.");
            SceneNavigator.get().goTo(Route.SEATING);
            return;
        }
        state.setDineIn(true);
        showOrderType();
        refresh();
    }

    @FXML
    private void onTakeawaySelected(ActionEvent event) {
        state.setDineIn(false);
        showOrderType();
        refresh();
    }

    @FXML
    private void onAskAi(ActionEvent event) {
        chatPanelController.focusInput();
    }

    @FXML
    private void onTakeawayToTable(ActionEvent event) {
        state.setDineIn(!state.isDineIn());
        showOrderType();
        refresh();
    }

    @FXML
    private void onChangeTable(ActionEvent event) {
        SceneNavigator.get().goTo(Route.SEATING);
    }

    @FXML
    private void onConfirm(ActionEvent event) {
        if (state.cartCount() == 0) {
            Dialogs.info("Your order is empty", "Add something from the menu or ask LYS Kopi AI first.");
            return;
        }
        // The Order page is the quote: Confirm sends the order to the kitchen straight away.
        chatPanelController.sendUserMessage("Confirm order");
    }

    // ---- rendering ----------------------------------------------------------------

    private void refresh() {
        List<CartLine> lines = state.cartLines();
        int count = state.cartCount();
        countPill.setText(count + (count == 1 ? " item" : " items"));

        if (!savingNote) {
            linesBox.getChildren().clear();
            for (CartLine line : lines) {
                linesBox.getChildren().add(lineRow(line));
            }
        }
        boolean empty = lines.isEmpty();
        linesBox.setVisible(!empty);
        linesBox.setManaged(!empty);
        emptyState.setVisible(empty);
        emptyState.setManaged(empty);
        summaryCard.setVisible(!empty);
        summaryCard.setManaged(!empty);

        OrderDraft preview = state.previewOrder();
        subtotalLabel.setText(Money.format(preview.price().subtotalSen()));
        serviceLabel.setText(Money.format(preview.price().serviceChargeSen()));
        roundingLabel.setText(Money.format(preview.price().roundingSen()));
        totalLabel.setText(Money.format(preview.price().totalSen()));
        confirmButton.setText("Confirm order · " + Money.format(preview.price().totalSen()));
        serviceNameLabel.setText(my.edu.taylors.ap.ui.screens.util.Pricing.feeLabel(state.isDineIn()));
        boolean broken = preview.price().violatesRule();
        String message = broken ? preview.price().violation() : preview.price().note();
        ruleLabel.setText(message);
        ruleLabel.getStyleClass().remove("rule-error");
        if (broken) {
            ruleLabel.getStyleClass().add("rule-error");
        }
        ruleLabel.setVisible(!message.isEmpty());
        ruleLabel.setManaged(!message.isEmpty());
        confirmButton.setDisable(broken);
        promoBox.getChildren().clear();
        javafx.scene.Node promo = empty ? null
                : my.edu.taylors.ap.ui.screens.util.PromoBar.build(preview.price().subtotalSen());
        if (promo != null) {
            promoBox.getChildren().add(promo);
        }
        promoBox.setVisible(promo != null);
        promoBox.setManaged(promo != null);

        sentList.getChildren().clear();
        boolean anySent = false;
        for (int i = state.getSentOrders().size() - 1; i >= 0; i--) {
            SentOrder mine = state.getSentOrders().get(i);
            if (state.ownsOrder(mine)) {
                sentList.getChildren().add(sentRow(mine));
                anySent = true;
            }
        }
        sentSection.setVisible(anySent);
        sentSection.setManaged(anySent);

        boolean locked = state.isTableLocked();
        changeTableButton.setText(locked
                ? "🍴 Table " + state.getTableNo() + " (can't change after ordering)"
                : state.isDineIn() && state.getTableNo() > 0
                        ? "🍴 Change table (now " + state.getTableNo() + ")" : "🍴 Change table");
        changeTableButton.setDisable(locked);
        boolean hasTable = state.getSelectedTable().isPresent();
        takeawayToTableButton.setVisible(hasTable);
        takeawayToTableButton.setManaged(hasTable);
        takeawayToTableButton.setDisable(false);
        takeawayToTableButton.setText(state.isDineIn()
                ? "🥡 Also want takeaway? Add a takeaway order for Table " + state.getTableNo()
                : "🍽 Back to dine in at Table " + state.getTableNo());
        showOrderType();
        relayout();
    }

    /** One order line: picture, name + unit price, − qty +, line total, note field. */
    private VBox lineRow(CartLine line) {
        MenuItem item = line.item();
        Node pic = Images.viewOrText(item.imageFile(), 40, 34, item.fallbackIcon(), "line-pic-fallback");
        HBox picBox = new HBox(pic);
        picBox.getStyleClass().add("line-pic");
        picBox.setAlignment(Pos.CENTER);
        picBox.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        Label name = new Label(item.name());
        name.getStyleClass().add("line-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        Label unit = new Label(Money.format(item.priceSen()));
        unit.getStyleClass().add("line-unit");
        VBox nameBox = new VBox(name, unit);
        nameBox.getStyleClass().add("line-name-box");
        HBox.setHgrow(nameBox, Priority.ALWAYS);

        Button minus = new Button("−");
        minus.getStyleClass().add("qty-btn");
        minus.setTooltip(new Tooltip(line.quantity() == 1 ? "Remove " + item.name() : "One less"));
        minus.setOnAction(e -> changeQuantity(item, line.quantity() - 1));
        Label qty = new Label(String.valueOf(line.quantity()));
        qty.getStyleClass().add("qty-value");
        Button plus = new Button("+");
        plus.getStyleClass().add("qty-btn");
        plus.setDisable(state.stockLeft(item) == 0);
        plus.setOnAction(e -> changeQuantity(item, line.quantity() + 1));
        HBox stepper = new HBox(minus, qty, plus);
        stepper.getStyleClass().add("qty");
        stepper.setAlignment(Pos.CENTER);
        stepper.setMinWidth(Region.USE_PREF_SIZE);

        Label total = new Label(Money.format(line.lineTotalSen()));
        total.getStyleClass().add("line-total");
        total.setMinWidth(Region.USE_PREF_SIZE);

        HBox top = new HBox(picBox, nameBox, stepper, total);
        top.getStyleClass().add("line-top");
        top.setAlignment(Pos.CENTER_LEFT);

        TextField note = new TextField(line.note());
        note.setPromptText("✏ Note");
        note.getStyleClass().add("line-note");
        note.setOnAction(e -> saveNote(item, note));
        note.focusedProperty().addListener((obs, was, is) -> {
            if (!is) {
                saveNote(item, note);
            }
        });
        VBox.setMargin(note, new Insets(0, 0, 0, 56));

        VBox row = new VBox(top, note);
        row.getStyleClass().add("order-line");
        return row;
    }

    private void changeQuantity(MenuItem item, int quantity) {
        String limit = state.limitWarning(item, quantity);
        if (limit != null) {
            Dialogs.warn("Order limit", limit);
            return;
        }
        if (!state.setQuantity(item, quantity)) {
            Dialogs.warn("Not enough stock", "Only " + (state.stockLeft(item) + state.cartQuantity(item))
                    + " " + item.name() + " available.");
        }
    }

    private void saveNote(MenuItem item, TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        if (text.length() > MAX_NOTE_LENGTH) {
            Dialogs.warn("Note too long", "Please keep notes under " + MAX_NOTE_LENGTH + " characters.");
            field.setText(text.substring(0, MAX_NOTE_LENGTH));
            return;
        }
        savingNote = true;
        try {
            state.setNote(item, text);
        } finally {
            savingNote = false;
        }
    }

    /** "📋 T6-0001-001 / 3 · RM8.00 · Sent to kitchen ›" – opens the receipt. */
    private Button sentRow(SentOrder sent) {
        Label icon = new Label("📋");
        icon.getStyleClass().add("mo-ic");
        icon.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Label id = new Label(sent.id());
        id.getStyleClass().add("mo-id");
        Label summary = new Label(sent.summaryLine(Money.format(sent.order().price().totalSen())));
        summary.getStyleClass().add("mo-sub");
        if (sent.status() == SentOrder.Status.CANCELLED) {
            summary.getStyleClass().add("mo-cancelled");
        }
        VBox text = new VBox(id, summary);
        HBox.setHgrow(text, Priority.ALWAYS);
        Label go = new Label("›");
        go.getStyleClass().add("mo-go");
        HBox content = new HBox(icon, text, go);
        content.getStyleClass().add("mo-item");
        content.setAlignment(Pos.CENTER_LEFT);

        Button row = new Button();
        row.setGraphic(content);
        row.getStyleClass().add("mo-row");
        row.setMaxWidth(Double.MAX_VALUE);
        content.prefWidthProperty().bind(row.widthProperty().subtract(4));
        row.setOnAction(e -> Receipts.open(sent));
        return row;
    }

    private void showOrderType() {
        dineInToggle.setSelected(state.isDineIn());
        takeawayToggle.setSelected(!state.isDineIn());
    }

    /** Side by side when there is room (Figma), otherwise stacked; never wider than Figma's 720. */
    private void relayout() {
        double width = orderScroll.getWidth() - 4;
        if (width <= 0) {
            return;
        }
        boolean hasSummary = summaryCard.isManaged();
        boolean sideBySide = hasSummary && width >= SIDE_BY_SIDE_MIN;
        double gap = orderContent.getHgap();
        double orderWidth = sideBySide
                ? Math.min(ORDER_MAX_WIDTH, width - gap - SUMMARY_WIDTH)
                : Math.min(ORDER_MAX_WIDTH, width);
        yourOrderBox.setPrefWidth(orderWidth);
        yourOrderBox.setMaxWidth(orderWidth);
        double summaryWidth = sideBySide ? SUMMARY_WIDTH : Math.min(ORDER_MAX_WIDTH, width);
        summaryCard.setPrefWidth(summaryWidth);
        summaryCard.setMaxWidth(summaryWidth);
        orderContent.setPrefWrapLength(width);
    }
}
