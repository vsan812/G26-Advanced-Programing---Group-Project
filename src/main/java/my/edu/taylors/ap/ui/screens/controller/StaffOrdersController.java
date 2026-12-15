// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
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
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Money;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import my.edu.taylors.ap.ui.screens.util.Dialogs;

/** Figma frame 17 – every order of the day with search, type and status filters and row actions. */
public class StaffOrdersController {

    /** Column widths from Figma (ORDER 132, WHERE 165, TIME 85, TOTAL 87, STATUS 186, ACTION 210; ITEMS takes the rest). */
    private static final double[] COLUMN_WIDTHS = {132, 165, 85, 0, 87, 186, 210};
    /** Minimums sum to 648 px so the table still fits at 960 px window width. */
    private static final double[] COLUMN_MIN = {80, 90, 56, 120, 62, 110, 130};

    @FXML private VBox staffOrdersRoot;
    @FXML private HBox topBar;
    @FXML private TopBarController topBarController;
    @FXML private VBox staffMenu;
    @FXML private StaffMenuController staffMenuController;
    @FXML private HBox staffStats;
    @FXML private ScrollPane staffScroll;
    @FXML private VBox ordersCard;
    @FXML private Label summaryLabel;
    @FXML private TextField searchField;
    @FXML private ToggleButton typeAllToggle;
    @FXML private ToggleButton typeDineToggle;
    @FXML private ToggleButton typeTakeawayToggle;
    @FXML private FlowPane filterChips;
    @FXML private HBox headerRow;
    @FXML private Label hOrder;
    @FXML private Label hWhere;
    @FXML private Label hTime;
    @FXML private Label hItems;
    @FXML private Label hTotal;
    @FXML private Label hStatus;
    @FXML private Label hAction;
    @FXML private VBox ordersList;
    @FXML private Label emptyLabel;
    @FXML private Button clearFiltersButton;

    private final AppState state = AppState.get();
    private final ToggleGroup typeGroup = new ToggleGroup();
    private final ToggleGroup statusGroup = new ToggleGroup();
    /** Status filters in Figma order; "All" is the default. */
    private final Map<String, Predicate<SentOrder>> statusFilters = new LinkedHashMap<>();
    private String statusFilter = "All";
    private Timeline ticker;

    @FXML
    private void initialize() {
        topBarController.showLogout(true);
        staffMenuController.setActive(Route.STAFF_ORDERS);

        statusFilters.put("🔥 Ongoing", o -> !o.isCancelled() && (o.isInKitchen() || !o.isPaid()));
        statusFilters.put("🧑‍🍳 In kitchen", SentOrder::isInKitchen);
        statusFilters.put("📋 Unpaid", o -> !o.isCancelled() && !o.isPaid());
        statusFilters.put("💰 Paid", SentOrder::isPaid);
        statusFilters.put("✖ Cancelled", SentOrder::isCancelled);
        statusFilters.put("All", o -> true);

        typeAllToggle.setToggleGroup(typeGroup);
        typeDineToggle.setToggleGroup(typeGroup);
        typeTakeawayToggle.setToggleGroup(typeGroup);
        typeAllToggle.setSelected(true);

        Label[] headers = {hOrder, hWhere, hTime, hItems, hTotal, hStatus, hAction};
        for (int i = 0; i < headers.length; i++) {
            size(headers[i], i);
        }

        searchField.textProperty().addListener((obs, o, n) -> refresh());
        refresh();
        state.addOrderListener(this::refresh);

        ticker = new Timeline(new KeyFrame(Duration.seconds(30), e -> refresh()));
        ticker.setCycleCount(Animation.INDEFINITE);
        ticker.play();
        staffOrdersRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                ticker.stop();
            }
        });
    }

    @FXML
    private void onTypeFilter(ActionEvent event) {
        if (typeGroup.getSelectedToggle() == null) {
            typeAllToggle.setSelected(true);
        }
        refresh();
    }

    @FXML
    private void onClearFilters(ActionEvent event) {
        searchField.clear();
        typeAllToggle.setSelected(true);
        statusFilter = "All";
        refresh();
    }

    private void refresh() {
        Instant now = Instant.now();
        List<SentOrder> all = new ArrayList<>(state.getSentOrders());
        java.util.Collections.reverse(all); // newest first, as in Figma

        // Orders matching search + type (status counts are shown for these).
        List<SentOrder> base = new ArrayList<>();
        for (SentOrder o : all) {
            if (matchesType(o) && matchesSearch(o)) {
                base.add(o);
            }
        }
        buildChips(base);

        Predicate<SentOrder> statusTest = statusFilters.getOrDefault(statusFilter, o -> true);
        ordersList.getChildren().clear();
        int shown = 0;
        for (SentOrder o : base) {
            if (statusTest.test(o)) {
                ordersList.getChildren().add(row(o, now));
                shown++;
            }
        }
        boolean empty = shown == 0;
        emptyLabel.setText(all.isEmpty() ? "No orders yet today." : "No orders match these filters.");
        emptyLabel.setVisible(empty);
        emptyLabel.setManaged(empty);
        boolean filtered = !statusFilter.equals("All") || !typeAllToggle.isSelected()
                || !searchField.getText().isBlank();
        clearFiltersButton.setVisible(filtered);
        clearFiltersButton.setManaged(filtered);

        long open = 0;
        for (SentOrder o : all) {
            if (!o.isCancelled()) {
                open += o.order().price().totalSen();
            }
        }
        summaryLabel.setText(all.size() + (all.size() == 1 ? " order · " : " orders · ") + Money.format(open));
    }

    private void buildChips(List<SentOrder> base) {
        filterChips.getChildren().clear();
        for (Map.Entry<String, Predicate<SentOrder>> e : statusFilters.entrySet()) {
            int count = 0;
            for (SentOrder o : base) {
                if (e.getValue().test(o)) {
                    count++;
                }
            }
            Label badge = new Label(String.valueOf(count));
            badge.getStyleClass().add("chip-count");
            ToggleButton chip = new ToggleButton(e.getKey());
            chip.setGraphic(badge);
            chip.setContentDisplay(ContentDisplay.RIGHT);
            chip.getStyleClass().add("filter-chip");
            chip.setToggleGroup(statusGroup);
            chip.setSelected(e.getKey().equals(statusFilter));
            chip.setMinWidth(Region.USE_PREF_SIZE);
            String key = e.getKey();
            chip.setOnAction(ev -> {
                statusFilter = key;
                refresh();
            });
            filterChips.getChildren().add(chip);
        }
    }

    private boolean matchesType(SentOrder o) {
        if (typeDineToggle.isSelected()) {
            return o.dineIn();
        }
        if (typeTakeawayToggle.isSelected()) {
            return !o.dineIn();
        }
        return true;
    }

    /** Matches order id, "table 6" / "6", "takeaway", or a dish name. */
    private boolean matchesSearch(SentOrder o) {
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return true;
        }
        if (o.id().toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        String where = o.dineIn() ? "table " + o.order().tableNo() : "takeaway";
        if (where.contains(q) || (o.dineIn() && q.equals(String.valueOf(o.order().tableNo())))) {
            return true;
        }
        for (CartLine line : o.order().lines()) {
            if (line.item().name().toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    private HBox row(SentOrder o, Instant now) {
        Label id = new Label(o.id());
        id.getStyleClass().add("cell-id");

        Label where = new Label(o.dineIn()
                ? "🍴 Table " + o.order().tableNo() + " · " + o.order().pax() + " pax" : "🥡 Takeaway");
        where.getStyleClass().add("cell-text");
        where.setWrapText(true);
        where.setMinHeight(Region.USE_PREF_SIZE);

        Label time = new Label(StaffCards.timeLine(o, now));
        time.getStyleClass().add("cell-time");

        VBox items = new VBox();
        items.getStyleClass().add("cell-items");
        for (CartLine line : o.order().lines()) {
            HBox lineRow = StaffCards.lineRow(line, "cell-item-text");
            lineRow.getChildren().remove(lineRow.getChildren().size() - 1); // no per-line amount here
            items.getChildren().add(lineRow);
        }
        if (!o.order().allergies().isEmpty()) {
            Label allergy = new Label("⚠ " + String.join(", ", o.order().allergies()));
            allergy.getStyleClass().add("cell-allergy");
            allergy.setMinWidth(Region.USE_PREF_SIZE);
            HBox allergyBox = new HBox(allergy);
            items.getChildren().add(allergyBox);
        }

        Label total = new Label(Money.format(o.order().price().totalSen()));
        total.getStyleClass().add("cell-total");

        FlowPane status = new FlowPane(StaffCards.statusChip(o));
        status.getStyleClass().add("cell-status");
        if (o.isPaid()) {
            status.getChildren().add(StaffCards.paidChip());
        }

        FlowPane action = new FlowPane();
        action.getStyleClass().add("cell-action");
        action.setAlignment(Pos.CENTER_LEFT);
        if (o.isCancelled()) {
            Label note = new Label(o.isCancelledByStaff() ? "Cancelled by staff" : "Cancelled by customer");
            note.getStyleClass().add("cell-muted");
            note.setWrapText(true);
            note.setMinHeight(Region.USE_PREF_SIZE);
            action.getChildren().add(note);
        } else {
            Button kitchen = StaffCards.kitchenButton(o, false);
            if (kitchen != null) {
                action.getChildren().add(kitchen);
            }
            Button pay = StaffCards.payButton(o);
            if (pay != null) {
                action.getChildren().add(pay);
            }
            if (!o.isPaid()) {
                Button cancelBtn = new Button("✖ Cancel order");
                cancelBtn.getStyleClass().add("btn-danger-sm");
                cancelBtn.setOnAction(e -> {
                    ButtonType yes = new ButtonType("Cancel order", ButtonBar.ButtonData.OK_DONE);
                    ButtonType no = new ButtonType("Keep", ButtonBar.ButtonData.CANCEL_CLOSE);
                    var answer = Dialogs.ask("Cancel order " + o.id(),
                            "Cancel this whole order? The customer will need a new order with the correct items.", yes, no);
                    if (answer.isPresent() && answer.get() == yes) {
                        try {
                            state.staffCancelOrder(o.id());
                        } catch (RuntimeException ex) {
                            Dialogs.error("Cannot cancel", ex.getMessage(), null);
                        }
                    }
                });
                action.getChildren().add(cancelBtn);
            }
            if (action.getChildren().isEmpty()) {
                Label done = new Label("✓ Done");
                done.getStyleClass().add("cell-muted");
                action.getChildren().add(done);
            }
        }

        Region[] cells = {id, where, time, items, total, status, action};
        for (int i = 0; i < cells.length; i++) {
            size(cells[i], i);
        }
        HBox row = new HBox(cells);
        row.getStyleClass().add("order-row");
        if (o.isCancelled()) {
            row.getStyleClass().add("row-cancelled");
        }
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Fixed-width columns from Figma; ITEMS grows. */
    private static void size(Region cell, int column) {
        double width = COLUMN_WIDTHS[column];
        cell.setMinWidth(COLUMN_MIN[column]);
        if (width == 0) {
            cell.setPrefWidth(200);
            cell.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(cell, Priority.ALWAYS);
        } else {
            cell.setPrefWidth(width);
            cell.setMaxWidth(width);
            HBox.setHgrow(cell, Priority.SOMETIMES);
        }
    }
}
