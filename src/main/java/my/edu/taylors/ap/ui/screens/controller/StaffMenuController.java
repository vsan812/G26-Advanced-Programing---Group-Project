// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;

/** Staff sidebar: the four staff screens, live badges for ongoing orders and bills to collect. */
public class StaffMenuController {

    @FXML private VBox staffMenu;
    @FXML private Button navTables;
    @FXML private HBox navTablesContent;
    @FXML private Button navOrders;
    @FXML private HBox navOrdersContent;
    @FXML private Label ordersBadge;
    @FXML private Button navPayment;
    @FXML private HBox navPaymentContent;
    @FXML private Label paymentBadge;
    @FXML private Button navStock;
    @FXML private HBox navStockContent;

    private final AppState state = AppState.get();
    private Route active = Route.STAFF_TABLES;

    @FXML
    private void initialize() {
        fit(navTables, navTablesContent);
        fit(navOrders, navOrdersContent);
        fit(navPayment, navPaymentContent);
        fit(navStock, navStockContent);
        refreshBadges();
        state.addOrderListener(this::refreshBadges);
    }

    /** Highlights the current screen. Called by the screen that includes the menu. */
    public void setActive(Route route) {
        active = route;
        mark(navTables, route == Route.STAFF_TABLES);
        mark(navOrders, route == Route.STAFF_ORDERS);
        mark(navPayment, route == Route.STAFF_PAYMENT);
        mark(navStock, route == Route.STAFF_STOCK);
    }

    @FXML
    private void onTables(ActionEvent event) {
        open(Route.STAFF_TABLES);
    }

    @FXML
    private void onOrders(ActionEvent event) {
        open(Route.STAFF_ORDERS);
    }

    @FXML
    private void onPayment(ActionEvent event) {
        open(Route.STAFF_PAYMENT);
    }

    @FXML
    private void onStock(ActionEvent event) {
        open(Route.STAFF_STOCK);
    }

    private void open(Route route) {
        if (route != active) {
            SceneNavigator.get().replace(route);
        }
    }

    private void refreshBadges() {
        showBadge(ordersBadge, state.ongoingCount());
        showBadge(paymentBadge, state.billsToCollect().size());
    }

    private static void showBadge(Label badge, int count) {
        badge.setText(String.valueOf(count));
        badge.setVisible(count > 0);
        badge.setManaged(count > 0);
    }

    private static void mark(Button button, boolean on) {
        button.getStyleClass().removeAll("active");
        if (on) {
            button.getStyleClass().add("active");
        }
    }

    /** The graphic fills the button so the badge sits on the right edge. */
    private static void fit(Button button, HBox content) {
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        content.prefWidthProperty().bind(button.widthProperty().subtract(28));
    }
}
