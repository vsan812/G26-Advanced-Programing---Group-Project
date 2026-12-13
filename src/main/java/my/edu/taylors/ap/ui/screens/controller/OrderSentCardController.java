// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Receipts;

/** "Order sent! 🎉" with a live "Cancel (Ns)" button (frame 10). */
public class OrderSentCardController {

    @FXML private VBox sentCard;
    @FXML private Label headlineLabel;
    @FXML private Label orderIdLabel;
    @FXML private Label statusLabel;
    @FXML private Button cancelButton;
    @FXML private Button receiptButton;

    private final AppState state = AppState.get();
    private SentOrder order;
    private ChatPanelController chat;
    private Timeline ticker;

    /** Fills the card. Called by ChatCards right after loading. */
    public void show(String orderId, ChatPanelController chatPanel) {
        this.chat = chatPanel;
        this.order = state.findSentOrder(orderId).orElse(null);
        orderIdLabel.setText(orderId);
        if (order == null) {
            statusLabel.setText("Order not found");
            cancelButton.setVisible(false);
            receiptButton.setDisable(true);
            return;
        }
        refresh();
        ticker = new Timeline(new KeyFrame(Duration.seconds(1), e -> refresh()));
        ticker.setCycleCount(Animation.INDEFINITE);
        ticker.play();
        // Stop ticking when the chat is rebuilt or the screen changes.
        sentCard.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                ticker.stop();
            }
        });
        state.addOrderListener(this::refresh);
    }

    @FXML
    private void onCancel(ActionEvent event) {
        if (order == null || !order.canCancel(Instant.now())) {
            refresh();
            return;
        }
        ButtonType yes = new ButtonType("Cancel order", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Keep it", ButtonBar.ButtonData.CANCEL_CLOSE);
        boolean confirmed = Dialogs.ask("Cancel order " + order.id() + "?",
                "The kitchen will not prepare this order.", yes, no)
                .filter(answer -> answer == yes).isPresent();
        if (confirmed) {
            chat.cancelOrder(order.id());
        }
        refresh();
    }

    @FXML
    private void onViewReceipt(ActionEvent event) {
        if (order != null) {
            Receipts.open(order);
        }
    }

    private void refresh() {
        if (order == null) {
            return;
        }
        long left = order.secondsLeftToCancel(Instant.now());
        boolean cancelled = order.status() == SentOrder.Status.CANCELLED;
        headlineLabel.setText(cancelled ? "Order cancelled" : "Order sent! 🎉");
        statusLabel.setText(cancelled ? "✖ Cancelled" : "📋 " + order.statusLabel());
        cancelButton.setText("Cancel (" + left + "s)");
        cancelButton.setVisible(left > 0);
        cancelButton.setManaged(left > 0);
        sentCard.getStyleClass().removeAll("cancelled");
        if (cancelled) {
            sentCard.getStyleClass().add("cancelled");
        }
        if ((left == 0 || cancelled) && ticker != null) {
            ticker.stop();
        }
    }
}
