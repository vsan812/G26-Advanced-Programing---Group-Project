// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Money;

/** The six KPI cards on top of every staff screen, kept live from AppState. */
public class StaffStatsController {

    @FXML private HBox staffStats;
    @FXML private Label tablesValue;
    @FXML private Label guestsValue;
    @FXML private Label kitchenValue;
    @FXML private Label takeawayValue;
    @FXML private Label unpaidValue;
    @FXML private Label paidValue;

    private final AppState state = AppState.get();

    @FXML
    private void initialize() {
        refresh();
        state.addOrderListener(this::refresh);
    }

    private void refresh() {
        tablesValue.setText(state.tablesInUse() + "/" + state.getTables().size());
        guestsValue.setText(String.valueOf(state.guestsSeated()));
        kitchenValue.setText(String.valueOf(state.ordersInKitchen()));
        takeawayValue.setText(String.valueOf(state.takeawayOpen()));
        unpaidValue.setText(Money.format(state.unpaidSen()));
        paidValue.setText(Money.format(state.paidTodaySen()));
    }
}
