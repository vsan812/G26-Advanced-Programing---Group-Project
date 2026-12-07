// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.util.ArrayList;
import java.util.List;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;

/** Figma frame 20 – portions left per dish today: limited (stepper), unlimited, or sold out. */
public class StaffStockController {

    private static final int RESTOCK = 10;
    private static final int MAX_PORTIONS = 999;
    private static final double TWO_COLUMNS_MIN = 760;

    @FXML private VBox staffStockRoot;
    @FXML private HBox topBar;
    @FXML private TopBarController topBarController;
    @FXML private VBox staffMenu;
    @FXML private StaffMenuController staffMenuController;
    @FXML private HBox staffStats;
    @FXML private ScrollPane staffScroll;
    @FXML private VBox stockCard;
    @FXML private Label stockSummary;
    @FXML private FlowPane stockGrid;

    private final AppState state = AppState.get();
    private final List<HBox> rows = new ArrayList<>();

    @FXML
    private void initialize() {
        topBarController.showLogout(true);
        staffMenuController.setActive(Route.STAFF_STOCK);
        refresh();
        state.addCartListener(this::refresh);
        staffScroll.widthProperty().addListener((obs, o, n) -> relayout());
    }

    private void refresh() {
        stockGrid.getChildren().clear();
        rows.clear();
        int soldOut = 0;
        int low = 0;
        for (MenuItem item : state.getMenu()) {
            int left = state.stockLeft(item);
            if (left == 0) {
                soldOut++;
            } else if (left > 0 && left <= MenuItem.LOW_STOCK) {
                low++;
            }
            HBox row = row(item, left);
            rows.add(row);
            stockGrid.getChildren().add(row);
        }
        stockSummary.setText(soldOut + " sold out · " + low + " running low");
        relayout();
    }

    private HBox row(MenuItem item, int left) {
        Node picture = Images.viewOrText(item.imageFile(), 56, 56, item.fallbackIcon(), "food-fallback");
        StackPaneHolder.clip(picture);
        HBox pictureBox = new HBox(picture);
        pictureBox.getStyleClass().add("stock-picture");
        pictureBox.setAlignment(Pos.CENTER);
        pictureBox.setMinSize(60, 60);

        Label name = new Label(item.name());
        name.getStyleClass().add("stock-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        Label code = new Label(item.code() + " · " + Money.format(item.priceSen()));
        code.getStyleClass().add("stock-code");
        VBox text = new VBox(name, code);
        text.setMinWidth(90);
        HBox.setHgrow(text, Priority.ALWAYS);

        FlowPane controls = new FlowPane();
        controls.getStyleClass().add("stock-controls");
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setPrefWrapLength(220);

        if (left < 0) {
            Label chip = new Label("∞ Unlimited");
            chip.getStyleClass().addAll("stock-chip", "chip-unlimited");
            controls.getChildren().addAll(chip,
                    action("Limit", "btn-soft-sm", () -> state.setRemaining(item, RESTOCK)),
                    action("Sold out", "btn-soft-sm", () -> confirmSoldOut(item)));
        } else if (left == 0) {
            Label chip = new Label("Sold out");
            chip.getStyleClass().addAll("stock-chip", "chip-soldout");
            controls.getChildren().addAll(chip,
                    action("Unlimited", "btn-soft-sm", () -> state.setUnlimited(item)),
                    action("Restock " + RESTOCK, "btn-dark-sm", () -> state.setRemaining(item, RESTOCK)));
        } else {
            Button minus = action("−", "stepper-btn", () -> state.setRemaining(item, left - 1));
            Label count = new Label(String.valueOf(left));
            count.getStyleClass().add("stepper-value");
            if (left <= MenuItem.LOW_STOCK) {
                count.getStyleClass().add("stepper-low");
            }
            Button plus = action("+", "stepper-btn", () -> state.setRemaining(item, Math.min(MAX_PORTIONS, left + 1)));
            plus.setDisable(left >= MAX_PORTIONS);
            HBox stepper = new HBox(minus, count, plus);
            stepper.getStyleClass().add("stepper");
            stepper.setAlignment(Pos.CENTER);
            controls.getChildren().addAll(stepper,
                    action("Unlimited", "btn-soft-sm", () -> state.setUnlimited(item)),
                    action("Sold out", "btn-soft-sm", () -> confirmSoldOut(item)));
        }

        HBox row = new HBox(pictureBox, text, controls);
        row.getStyleClass().add("stock-row");
        if (left == 0) {
            row.getStyleClass().add("row-soldout");
        }
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void confirmSoldOut(MenuItem item) {
        int inCart = state.portionsUsed(item);
        state.setSoldOut(item);
        if (inCart > 0) {
            Dialogs.info("Marked sold out",
                    item.name() + " is now sold out. Orders already sent are not changed.");
        }
    }

    /** Button whose action is wrapped so a bad value never crashes the screen. */
    private static Button action(String text, String styleClass, Runnable work) {
        Button b = new Button(text);
        b.getStyleClass().add(styleClass);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> {
            try {
                work.run();
            } catch (IllegalArgumentException | IllegalStateException ex) {
                Dialogs.warn("Stock not changed", ex.getMessage());
            }
        });
        return b;
    }

    /** Figma: two columns of rows; one column when narrow. */
    private void relayout() {
        double width = staffScroll.getWidth() - 48;
        if (width <= 0) {
            return;
        }
        double gap = stockGrid.getHgap();
        double rowWidth = width >= TWO_COLUMNS_MIN ? Math.floor((width - gap) / 2) : width;
        for (HBox row : rows) {
            row.setPrefWidth(rowWidth);
            row.setMaxWidth(rowWidth);
        }
        stockGrid.setPrefWrapLength(width);
    }

    /** Rounds food pictures like the menu cards. */
    private static final class StackPaneHolder {
        private StackPaneHolder() {
        }

        static void clip(Node picture) {
            if (picture instanceof javafx.scene.image.ImageView view) {
                javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(56, 56);
                clip.setArcWidth(16);
                clip.setArcHeight(16);
                view.setClip(clip);
            }
        }
    }
}
