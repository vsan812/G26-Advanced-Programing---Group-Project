// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Money;

/** Menu / Order tabs. Switching tabs swaps screens without growing the back stack. */
public class OrderTabsController {

    @FXML private HBox tabsBar;
    @FXML private ToggleButton menuTab;
    @FXML private ToggleButton orderTab;
    @FXML private Label orderBadge;

    private final AppState state = AppState.get();
    private final ToggleGroup tabs = new ToggleGroup();
    private Route active = Route.MAIN_PAGE;

    @FXML
    private void initialize() {
        menuTab.setToggleGroup(tabs);
        orderTab.setToggleGroup(tabs);
        orderTab.setContentDisplay(ContentDisplay.RIGHT);
        setActive(Route.MAIN_PAGE);
        showCart();
        state.addCartListener(this::showCart);
    }

    /** Called by the screen that includes the tabs. */
    public void setActive(Route route) {
        active = route;
        menuTab.setSelected(route == Route.MAIN_PAGE);
        orderTab.setSelected(route == Route.ORDER_PAGE);
    }

    @FXML
    private void onMenuTab(ActionEvent event) {
        switchTo(Route.MAIN_PAGE);
    }

    @FXML
    private void onOrderTab(ActionEvent event) {
        switchTo(Route.ORDER_PAGE);
    }

    private void switchTo(Route route) {
        if (route == active) {
            setActive(active); // a toggle can be clicked off; keep it on
            return;
        }
        SceneNavigator.get().replace(route);
    }

    /** "🛒 Order" when empty, "🛒 RM8.00 ③" when there is something in the order. */
    private void showCart() {
        int count = state.cartCount();
        boolean empty = count == 0;
        orderTab.setText(empty ? "🛒  Order" : "🛒  " + Money.format(state.previewOrder().price().totalSen()));
        orderBadge.setText(String.valueOf(count));
        orderBadge.setVisible(!empty);
        orderBadge.setManaged(!empty);
    }
}
