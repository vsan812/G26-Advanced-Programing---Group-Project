// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.controller;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import my.edu.taylors.ap.ui.screens.ScreensApp;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;
import my.edu.taylors.ap.ui.screens.util.Money;

/** Turns each {@link ChatEntry} into the node shown in the chat thread (frames 5–10). */
final class ChatCards {

    private ChatCards() {
    }

    static Node render(ChatEntry entry, ChatPanelController chat) {
        if (entry instanceof ChatEntry.User user) {
            return withTime(userRow(user.text()), entry, true);
        }
        if (entry instanceof ChatEntry.Bot bot) {
            return withTime(botRow(bot.markup()), entry, false);
        }
        if (entry instanceof ChatEntry.Tools tools) {
            // Customers don't see which tools the AI used; staff can read them in runtime/traces.
            javafx.scene.layout.Region hidden = new javafx.scene.layout.Region();
            hidden.setManaged(false);
            hidden.setVisible(false);
            return hidden;
        }
        if (entry instanceof ChatEntry.Suggestions suggestions) {
            return indented(suggestions(suggestions, chat));
        }
        if (entry instanceof ChatEntry.OrderPill pill) {
            return orderPill(pill);
        }
        if (entry instanceof ChatEntry.AllergyQuestion question) {
            return indented(allergyChips(question, chat));
        }
        if (entry instanceof ChatEntry.CheckOrder check) {
            return indented(checkCard(check, chat));
        }
        if (entry instanceof ChatEntry.HouseRules) {
            long subtotal = 0;
            for (CartLine line : AppState.get().cartLines()) {
                subtotal += line.lineTotalSen();
            }
            return indented(my.edu.taylors.ap.ui.screens.util.PromoBar.rulesCard(subtotal));
        }
        if (entry instanceof ChatEntry.OrderSent sent) {
            return indented(sentCard(sent, chat));
        }
        return new Label("");
    }

    // ---- bubbles --------------------------------------------------------------------

    private static final java.time.format.DateTimeFormatter TIME =
            java.time.format.DateTimeFormatter.ofPattern("h:mm a");

    /** Small grey line under a bubble: "Sent 8:01 PM" / "Received 8:01 PM · answered in 12s". */
    private static Node withTime(HBox row, ChatEntry entry, boolean sent) {
        my.edu.taylors.ap.ui.screens.state.AppState state = my.edu.taylors.ap.ui.screens.state.AppState.get();
        java.util.Optional<java.time.Instant> at = state.chatTime(entry);
        if (at.isEmpty()) {
            return row;
        }
        String clock = TIME.format(at.get().atZone(java.time.ZoneId.systemDefault()));
        StringBuilder text = new StringBuilder(sent ? "Sent " : "Received ").append(clock);
        if (!sent) {
            state.replyDelay(entry).filter(d -> d.getSeconds() >= 1)
                    .ifPresent(d -> text.append(" · answered in ").append(d.getSeconds()).append("s"));
        }
        Label stamp = new Label(text.toString());
        stamp.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #9a8b7c;");
        stamp.setPadding(new javafx.geometry.Insets(0, sent ? 4 : 0, 0, sent ? 0 : 40));
        VBox box = new VBox(2, row, stamp);
        box.setAlignment(sent ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        return box;
    }

    static HBox userRow(String text) {
        Label bubble = new Label(text);
        bubble.getStyleClass().add("msg-user");
        bubble.setWrapText(true);
        bubble.setMinHeight(Region.USE_PREF_SIZE);
        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);
        HBox row = new HBox(push, bubble);
        row.getStyleClass().add("msg-row");
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    static HBox botRow(String markup) {
        TextFlow bubble = richText(markup, "msg-bot-text", "msg-bot-bold");
        bubble.getStyleClass().add("msg-bot");
        bubble.setMinHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(bubble, Priority.SOMETIMES);
        HBox row = new HBox(avatar(30), bubble);
        row.getStyleClass().add("msg-row");
        row.setAlignment(Pos.BOTTOM_LEFT);
        return row;
    }

    /** "…" bubble shown while LYS Kopi AI is thinking (not stored in the log). */
    static HBox typingRow() {
        VBox bubble = new VBox(my.edu.taylors.ap.ui.screens.util.WaitingAnimation.create());
        bubble.getStyleClass().add("msg-bot");
        bubble.setMinHeight(Region.USE_PREF_SIZE);
        bubble.setMaxWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(avatar(30), bubble);
        row.getStyleClass().add("msg-row");
        row.setAlignment(Pos.BOTTOM_LEFT);
        return row;
    }

    /** {@code **bold**} → bold Text nodes inside a TextFlow. */
    static TextFlow richText(String markup, String textClass, String boldClass) {
        TextFlow flow = new TextFlow();
        String[] parts = markup.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty()) {
                continue;
            }
            Text t = new Text(parts[i]);
            t.getStyleClass().add(textClass);
            if (i % 2 == 1) {
                t.getStyleClass().add(boldClass);
            }
            flow.getChildren().add(t);
        }
        return flow;
    }

    static Node avatar(double size) {
        Node node = Images.viewOrText("mascot-mug.png", size, size, "☕", "avatar-fallback");
        HBox box = new HBox(node);
        box.setAlignment(Pos.CENTER);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.getStyleClass().add("avatar");
        return box;
    }

    private static HBox indented(Node content) {
        HBox row = new HBox(content);
        row.getStyleClass().add("msg-indented");
        HBox.setHgrow(content, Priority.ALWAYS);
        return row;
    }

    // ---- tool chip ------------------------------------------------------------------

    private static Node toolChip(ChatEntry.Tools tools) {
        int n = tools.toolNames().size();
        Button chip = new Button("⚙ LYS Kopi AI used " + n + (n == 1 ? " tool" : " tools"));
        chip.getStyleClass().add("tool-chip");
        chip.setTooltip(new Tooltip(String.join(", ", tools.toolNames())));
        chip.setOnAction(e -> Dialogs.info("Tools LYS Kopi AI used",
                String.join("\n", tools.toolNames())
                        + "\n\n(In this preview the answers are rule-based; the group project's agent "
                        + "will call these tools.)"));
        HBox box = new HBox(chip);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    // ---- KOPI AI SUGGESTS -----------------------------------------------------------

    private static VBox suggestions(ChatEntry.Suggestions suggestions, ChatPanelController chat) {
        AppState state = AppState.get();
        Label head = new Label("LYS KOPI AI SUGGESTS");
        head.getStyleClass().add("sg-head");
        VBox box = new VBox(head);
        box.getStyleClass().add("sg-list");
        for (String id : suggestions.itemIds()) {
            state.findById(id).ifPresent(item -> box.getChildren().add(
                    MenuCards.suggestionCard(item, state.allergenLine(item), state.conflicts(item),
                            chat::addItem, chat::askAbout)));
        }
        return box;
    }

    // ---- order pill -----------------------------------------------------------------

    private static Node orderPill(ChatEntry.OrderPill pill) {
        AppState state = AppState.get();
        Label icon = new Label("📋");
        icon.getStyleClass().add("pill-icon");
        icon.setMinWidth(Region.USE_PREF_SIZE);

        TextFlow summary = new TextFlow();
        summary.getStyleClass().add("pill-text");
        List<CartLine> lines = pill.lines();
        for (int i = 0; i < lines.size(); i++) {
            CartLine line = lines.get(i);
            Text name = new Text((i == 0 ? "" : ", ") + line.quantity() + "× " + line.item().name());
            name.getStyleClass().add("pill-name");
            summary.getChildren().add(name);
            if (line.hasNote()) {
                Text note = new Text(" (" + line.note() + ")");
                note.getStyleClass().add("pill-note");
                summary.getChildren().add(note);
            }
        }
        if (lines.isEmpty()) {
            Text empty = new Text("Your order is empty");
            empty.getStyleClass().add("pill-name");
            summary.getChildren().add(empty);
        }
        HBox.setHgrow(summary, Priority.ALWAYS);

        Label total = new Label(Money.format(pill.totalSen()));
        total.getStyleClass().add("pill-total");
        total.setMinWidth(Region.USE_PREF_SIZE);

        HBox row = new HBox(icon, summary, total);
        row.getStyleClass().add("order-pill");
        row.setAlignment(Pos.CENTER_LEFT);

        boolean old = pill.sentCountWhenShown() != state.sentCount();
        if (old) {
            row.getStyleClass().add("faded");
        } else {
            Button view = new Button("View");
            view.getStyleClass().add("pill-view");
            view.setMinWidth(Region.USE_PREF_SIZE);
            view.setOnAction(e -> ChatPanelController.openOrderPage());
            row.getChildren().add(view);
            long subtotal = 0;
            for (CartLine line : lines) {
                subtotal += line.lineTotalSen();
            }
            Node promo = my.edu.taylors.ap.ui.screens.util.PromoBar.build(subtotal);
            if (promo != null) {
                VBox withPromo = new VBox(6, row, promo);
                return withPromo;
            }
        }
        return row;
    }

    // ---- allergy chips --------------------------------------------------------------

    private static FlowPane allergyChips(ChatEntry.AllergyQuestion question, ChatPanelController chat) {
        FlowPane chips = new FlowPane();
        chips.getStyleClass().add("allergy-chips");
        List<Button> buttons = new ArrayList<>();
        // A "before sending" question that was already answered stays visible but inactive.
        boolean answered = question.beforeSending() && !AppState.get().isAwaitingAllergyCheck();
        for (String option : question.options()) {
            Button chip = new Button(option);
            chip.getStyleClass().add("allergy-chip");
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setOnAction(e -> {
                buttons.forEach(b -> b.setDisable(true));
                chip.getStyleClass().add("chosen");
                boolean none = option.equals(KopiAssistant.NO_ALLERGIES);
                String message = question.beforeSending() || none ? option : "Allergic to " + option;
                chat.sendUserMessage(message);
            });
            chip.setDisable(answered);
            buttons.add(chip);
            chips.getChildren().add(chip);
        }
        return chips;
    }

    // ---- FXML cards -----------------------------------------------------------------

    private static Node checkCard(ChatEntry.CheckOrder check, ChatPanelController chat) {
        try {
            FXMLLoader loader = loader("fxml/check-order-card.fxml");
            Parent card = loader.load();
            CheckOrderCardController controller = loader.getController();
            controller.show(check, chat);
            return card;
        } catch (IOException | RuntimeException e) {
            return cardError("Check your order", e);
        }
    }

    private static Node sentCard(ChatEntry.OrderSent sent, ChatPanelController chat) {
        try {
            FXMLLoader loader = loader("fxml/order-sent-card.fxml");
            Parent card = loader.load();
            OrderSentCardController controller = loader.getController();
            controller.show(sent.orderId(), chat);
            return card;
        } catch (IOException | RuntimeException e) {
            return cardError("Order " + sent.orderId() + " was sent", e);
        }
    }

    private static FXMLLoader loader(String path) {
        URL url = ScreensApp.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("Missing " + path);
        }
        return new FXMLLoader(url);
    }

    /** Text fallback so one broken card never breaks the whole chat. */
    private static Label cardError(String what, Exception e) {
        System.err.println("Could not load chat card (" + what + "): " + e);
        Label label = new Label(what + " (card could not be displayed)");
        label.getStyleClass().add("msg-bot");
        label.setWrapText(true);
        return label;
    }
}
