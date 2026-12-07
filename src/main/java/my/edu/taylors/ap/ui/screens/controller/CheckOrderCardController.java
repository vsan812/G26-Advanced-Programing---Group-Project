// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.model.OrderDraft;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Money;

/**
 * "Check your order ✨" (frame 9). The card is live only while the order is unchanged and
 * nothing has been sent since; otherwise it greys out like the old card in frame 10.
 */
public class CheckOrderCardController {

    @FXML private VBox checkCard;
    @FXML private Label whereChip;
    @FXML private VBox linesBox;
    @FXML private FlowPane breakdownRow;
    @FXML private Label subtotalLabel;
    @FXML private Label serviceLabel;
    @FXML private Label roundingLabel;
    @FXML private Label totalLabel;
    @FXML private Label staleLabel;
    @FXML private Button editButton;
    @FXML private Button sendButton;
    @FXML private Label sendTotalLabel;

    private final AppState state = AppState.get();
    private ChatEntry.CheckOrder entry;
    private ChatPanelController chat;

    @FXML
    private void initialize() {
        sendButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
    }

    /** Fills the card. Called by ChatCards right after loading. */
    public void show(ChatEntry.CheckOrder checkOrder, ChatPanelController chatPanel) {
        this.entry = checkOrder;
        this.chat = chatPanel;
        OrderDraft order = checkOrder.preview();

        whereChip.setText(order.whereLabel());
        linesBox.getChildren().clear();
        for (CartLine line : order.lines()) {
            linesBox.getChildren().add(lineRow(line));
        }
        subtotalLabel.setText("Subtotal " + Money.format(order.price().subtotalSen()));
        serviceLabel.setText(my.edu.taylors.ap.ui.screens.util.Pricing.feeLabel(order.dineIn()) + " "
                + Money.format(order.price().serviceChargeSen()));
        roundingLabel.setText("Rounding " + Money.format(order.price().roundingSen()));
        totalLabel.setText(Money.format(order.price().totalSen()));
        sendTotalLabel.setText(Money.format(order.price().totalSen()));

        refreshState();
        state.addCartListener(this::refreshState);
        state.addOrderListener(this::refreshState);
    }

    @FXML
    private void onEdit(ActionEvent event) {
        if (SceneNavigator.get().getCurrent() != Route.ORDER_PAGE) {
            SceneNavigator.get().replace(Route.ORDER_PAGE);
        }
    }

    @FXML
    private void onSend(ActionEvent event) {
        if (isLive()) {
            chat.sendToKitchen();
        } else {
            refreshState();
        }
    }

    private boolean isLive() {
        return entry != null
                && entry.cartVersion() == state.getCartVersion()
                && entry.sentCountWhenShown() == state.sentCount();
    }

    private void refreshState() {
        boolean live = isLive();
        boolean sent = entry != null && entry.sentCountWhenShown() != state.sentCount();
        editButton.setDisable(!live);
        sendButton.setDisable(!live);
        checkCard.getStyleClass().removeAll("stale");
        if (!live) {
            checkCard.getStyleClass().add("stale");
        }
        boolean showNote = !live && !sent;
        staleLabel.setText(showNote ? "Your order changed – say \"Confirm order\" for an updated check." : "");
        staleLabel.setVisible(showNote);
        staleLabel.setManaged(showNote);
    }

    /** "2× Teh Tarik less sugar ........ RM5.60" */
    private HBox lineRow(CartLine line) {
        Text name = new Text(line.quantity() + "× " + line.item().name());
        name.getStyleClass().add("check-line-text");
        TextFlow left = new TextFlow(name);
        if (line.hasNote()) {
            Text note = new Text(" " + line.note());
            note.getStyleClass().add("check-line-note");
            left.getChildren().add(note);
        }
        HBox.setHgrow(left, Priority.ALWAYS);
        Label amount = new Label(Money.format(line.lineTotalSen()));
        amount.getStyleClass().add("check-line-amount");
        amount.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(left, amount);
        row.getStyleClass().add("check-line");
        return row;
    }
}
