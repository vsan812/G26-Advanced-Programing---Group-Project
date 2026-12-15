// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.DiningTable;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.PhoneId;
import my.edu.taylors.ap.ui.screens.util.TraceWindow;

/**
 * Figma frames 2 + 3 – "Let's get you seated". Dine in: choose a table and party size.
 * Takeaway: see the queue. The switch maps to {@code AppState.dineIn}
 * (same meaning as {@code OrderRequest.dineIn}).
 */
public class SeatingController {

    private static final int TILES_PER_ROW = 6;

    @FXML private VBox seatingRoot;
    @FXML private VBox brandPanel;
    @FXML private BrandPanelController brandPanelController;
    @FXML private ScrollPane seatScroll;
    @FXML private VBox seatContent;
    @FXML private VBox seatWrap;
    @FXML private Button backButton;
    @FXML private VBox seatCard;
    @FXML private HBox orderTypeSeg;
    @FXML private ToggleButton dineInToggle;
    @FXML private ToggleButton takeawayToggle;
    @FXML private VBox dineInSection;
    @FXML private HBox tableRowTop;
    @FXML private HBox tableRowBottom;
    @FXML private VBox paxSection;
    @FXML private Button decreasePaxButton;
    @FXML private TextField paxField;
    @FXML private Button increasePaxButton;
    @FXML private HBox takeawaySection;
    @FXML private Label queueTitle;
    @FXML private Label errorLabel;
    @FXML private Button startButton;

    private final AppState state = AppState.get();
    private final ToggleGroup orderTypeGroup = new ToggleGroup();
    private final ToggleGroup tableGroup = new ToggleGroup();

    @FXML
    private void initialize() {
        brandPanelController.bindWidthTo(seatingRoot);
        state.refreshTables();     // tables with an open order in orders.json show as taken

        dineInToggle.setToggleGroup(orderTypeGroup);
        takeawayToggle.setToggleGroup(orderTypeGroup);
        buildTableTiles();

        // Re-read the typed number when the field loses focus.
        paxField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                commitTypedPax();
            }
        });

        refreshQueue();
        // Keep the queue number up to date while this screen is open (staff mark orders ready meanwhile).
        javafx.animation.Timeline queueTimer = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(5), e -> {
                    refreshQueue();
                }));
        queueTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        seatingRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                queueTimer.stop();
            } else {
                queueTimer.play();
            }
        });

        // No "Return to my table" button: a customer gets back in by choosing their table and typing the same phone.
        if (state.activePhoneId() == null) {
            Label comeBack = new Label("Already seated? Choose your table and type the same phone number to continue.");
            comeBack.getStyleClass().add("table-lock-note");
            comeBack.setWrapText(true);
            dineInSection.getChildren().add(0, comeBack);
        }
        showOrderType(state.isDineIn());
        showPax(state.getPax());
        if (state.isTableLocked()) {
            Label note = new Label("You have already ordered at Table " + state.getTableNo()
                    + ", so your table can't be changed. You can go back to it, or add a takeaway order"
                    + " and staff will bring it to your table.");
            note.getStyleClass().add("table-lock-note");
            note.setWrapText(true);
            dineInSection.getChildren().add(0, note);
        }
    }

    // ---------- handlers ----------

    @FXML
    private void onBack(ActionEvent event) {
        if (!SceneNavigator.get().goBack()) {
            SceneNavigator.get().home();
        }
    }

    @FXML
    private void onDineInSelected(ActionEvent event) {
        state.setDineIn(true);
        showOrderType(true);
    }

    @FXML
    private void onTakeawaySelected(ActionEvent event) {
        state.setDineIn(false);
        showOrderType(false);
    }

    @FXML
    private void onDecreasePax(ActionEvent event) {
        if (commitTypedPax()) {
            showPax(state.getPax() - 1);
        }
    }

    @FXML
    private void onIncreasePax(ActionEvent event) {
        if (commitTypedPax()) {
            showPax(state.getPax() + 1);
        }
    }

    @FXML
    private void onPaxTyped(ActionEvent event) {
        commitTypedPax();
    }

    @FXML
    private void onStart(ActionEvent event) {
        if (state.isDineIn()) {
            if (!commitTypedPax()) {
                return;
            }
            DiningTable table = state.getSelectedTable().orElse(null);
            if (table == null) {
                showError("Please choose your table first – the number is on the table stand.");
                return;
            }
            enterWithPhone(table.getNumber());
            return;
        }
        hideError();
        SceneNavigator.get().goTo(Route.MAIN_PAGE);
    }

    /**
     * Dine in: the table is linked to the customer's phone. A free table asks for a number to link; a seated
     * table opens only for the same number. The customer already at this table is not asked again.
     * Only the "ph-..." hash leaves this method; the typed number is never stored, logged or traced.
     */
    private void enterWithPhone(int tableNo) {
        boolean seated = state.getSession(tableNo).isPresent() || state.hasPhone(tableNo);
        // the customer on screen keeps their number for their own table or a free one (Change table);
        // anyone opening another seated table must type that table's number
        String phoneId = state.isActiveCustomerTable(tableNo) || !seated ? state.activePhoneId() : null;
        if (phoneId == null) {
            String message = seated
                    ? "Table " + tableNo + " is in use. Type the phone number you gave when you sat down."
                    : "Type your phone number (e.g. 012-345 6789). You'll use it to get back to Table " + tableNo
                            + " if you log out or the app closes.";
            while (phoneId == null) {
                java.util.Optional<String> typed = Dialogs.askText("Your phone number", message, "01x-xxxxxxx");
                if (typed.isEmpty()) {
                    return;                                  // Cancel: stay on this screen
                }
                if (PhoneId.isValid(typed.get())) {
                    phoneId = PhoneId.hash(typed.get());
                } else {
                    message = "That doesn't look like a Malaysian mobile number. Please type it like 012-345 6789.";
                }
            }
        }
        AppState.TableEntry result = state.enterTable(tableNo, state.getPax(), phoneId, java.time.Instant.now());
        switch (result) {
            case NEW -> {
                TraceWindow.note("app.phone", "table", String.valueOf(tableNo), "result", "phone.new", "id", phoneId);
                hideError();
                SceneNavigator.get().goTo(Route.MAIN_PAGE);
            }
            case RESUMED -> {
                TraceWindow.note("app.phone", "table", String.valueOf(tableNo), "result", "phone.ok", "id", phoneId);
                hideError();
                SceneNavigator.get().replace(Route.MAIN_PAGE);
            }
            case WRONG -> {
                TraceWindow.note("app.phone", "table", String.valueOf(tableNo), "result", "phone.wrong");
                int left = state.wrongTriesLeft(tableNo);
                showError("Sorry, that number doesn't match Table " + tableNo + ". Please try again ("
                        + left + (left == 1 ? " try" : " tries") + " left), or ask our staff for help.");
            }
            case LOCKED -> {
                TraceWindow.note("app.phone", "table", String.valueOf(tableNo), "result", "phone.locked");
                showError("Too many wrong numbers for Table " + tableNo + ". Please wait a minute and try again,"
                        + " or ask our staff for help.");
            }
            case NEEDS_STAFF -> showError("Table " + tableNo + " is in use. If it's your table, please ask our staff"
                    + " to help you.");
            case PHONE_IN_USE -> showError("This number is already linked to another table. Please go back to that"
                    + " table, or ask our staff for help.");
        }
    }

    // ---------- table grid ----------

    private void buildTableTiles() {
        tableRowTop.getChildren().clear();
        tableRowBottom.getChildren().clear();
        int selected = state.getTableNo();
        int index = 0;
        for (DiningTable table : state.getTables()) {
            ToggleButton tile = tableTile(table);
            if (table.getNumber() == selected) {
                tile.setSelected(true);
            }
            (index < TILES_PER_ROW ? tableRowTop : tableRowBottom).getChildren().add(tile);
            index++;
        }
        tableGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle != null && newToggle.getUserData() instanceof DiningTable table) {
                state.setSelectedTable(table);
                hideError();
                showPax(state.getPax()); // clamps to the new table's seats
            } else if (newToggle == null) {
                state.setSelectedTable(null);
                refreshStartText();
            }
        });
    }

    private ToggleButton tableTile(DiningTable table) {
        Label number = new Label(String.valueOf(table.getNumber()));
        number.getStyleClass().add("table-number");
        Label seats = new Label("👥 " + table.getSeats() + " seats");
        seats.getStyleClass().add("table-seats");
        Label status = new Label(table.statusLabel());
        status.getStyleClass().add("table-status");
        if (!table.isFree()) {
            status.getStyleClass().add("taken");
        }
        VBox content = new VBox(number, seats, status);
        content.getStyleClass().add("table-tile-content");
        content.setAlignment(Pos.CENTER);

        ToggleButton tile = new ToggleButton();
        tile.setGraphic(content);
        tile.setUserData(table);
        tile.setToggleGroup(tableGroup);
        tile.getStyleClass().add("table-tile");
        tile.setMaxWidth(Double.MAX_VALUE);
        // Taken tables can't be chosen – except this customer's own table, or a seated table linked to a phone
        // (its customer gets back in with the same number). A busy table with no phone needs staff.
        tile.setDisable((!table.isFree() && !state.isActiveCustomerTable(table.getNumber())
                && !state.hasPhone(table.getNumber()))
                || (state.isTableLocked() && table.getNumber() != state.getTableNo()));
        HBox.setHgrow(tile, Priority.ALWAYS);
        return tile;
    }

    // ---------- helpers ----------

    private void showOrderType(boolean dineIn) {
        dineInToggle.setSelected(dineIn);
        takeawayToggle.setSelected(!dineIn);
        dineInSection.setVisible(dineIn);
        dineInSection.setManaged(dineIn);
        takeawaySection.setVisible(!dineIn);
        takeawaySection.setManaged(!dineIn);
        hideError();
        if (dineIn) {
            showPax(state.getPax());
        }
        refreshStartText();
    }

    /** Parses the typed party size; shows an inline error when it is not a valid whole number. */
    private boolean commitTypedPax() {
        String raw = paxField.getText() == null ? "" : paxField.getText().trim();
        try {
            int value = Integer.parseInt(raw);
            if (value < AppState.MIN_PAX || value > state.maxPax()) {
                showError("Number of people must be between " + AppState.MIN_PAX + " and " + state.maxPax() + ".");
                showPax(value);
                return false;
            }
            showPax(value);
            hideError();
            return true;
        } catch (NumberFormatException e) {
            showError("Please type a whole number for how many people.");
            paxField.setText(String.valueOf(state.getPax()));
            return false;
        }
    }

    /** Clamps to 1..seats, stores it and updates the − / + buttons. */
    private void showPax(int requested) {
        int clamped = Math.max(AppState.MIN_PAX, Math.min(requested, state.maxPax()));
        state.setPax(clamped);
        paxField.setText(String.valueOf(clamped));
        decreasePaxButton.setDisable(clamped <= AppState.MIN_PAX);
        increasePaxButton.setDisable(clamped >= state.maxPax());
        refreshStartText();
    }

    /** "No orders ahead of you" / "3 orders ahead of you" (orders from other customers still waiting). */
    private void refreshQueue() {
        int ahead = state.getOrdersAhead();
        queueTitle.setText(ahead == 0
                ? "No orders ahead of you right now"
                : ahead + (ahead == 1 ? " order" : " orders") + " ahead of you right now");
    }

    private void refreshStartText() {
        if (!state.isDineIn()) {
            startButton.setText("Start takeaway order →");
            return;
        }
        String tablePart = state.getSelectedTable().isPresent()
                ? "Table " + state.getTableNo() : "Choose a table";
        startButton.setText("Start ordering · " + tablePart + " · " + state.getPax() + " pax →");
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}
