// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import my.edu.taylors.ap.ui.screens.util.AiErrors;
import java.util.Locale;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;

/**
 * LYS Kopi AI panel (frames 4–10). The conversation is stored in {@code AppState.chatLog},
 * so it is rebuilt unchanged when the customer switches between the Menu and Order pages.
 */
public class ChatPanelController {

    /** Prompt cards in the welcome block (frame 4); hidden once the conversation starts. */
    private static final List<String> PROMPTS = List.of(
            "🍽️ Recommend me something",
            "🥜 I have a food allergy",
            "🧋 2 teh tarik + 1 roti canai",
            "🎁 Any promotions?");

    private static final int MAX_MESSAGE_LENGTH = 300;

    @FXML private VBox chatPanel;
    @FXML private HBox headAvatarHolder;
    @FXML private ScrollPane threadScroll;
    @FXML private VBox thread;
    @FXML private VBox heroBlock;
    @FXML private HBox heroAvatarHolder;
    @FXML private Label heroGreeting;
    @FXML private VBox promptGrid;
    @FXML private VBox messageList;
    @FXML private javafx.scene.layout.FlowPane quickReplies;
    @FXML private Button micButton;
    @FXML private TextField messageInput;
    @FXML private Button sendButton;

    private final AppState state = AppState.get();
    private final KopiAssistant assistant = new KopiAssistant(state);
    private boolean busy;

    @FXML
    private void initialize() {
        if (!state.hasAi() && chatPanel.lookup(".live-text") instanceof Label badge) {
            badge.setText("Offline");      // no real AI connected: the built-in demo replies are used
        }
        headAvatarHolder.getChildren().add(ChatCards.avatar(40));
        heroAvatarHolder.getChildren().add(ChatCards.avatar(72));
        heroGreeting.setText(state.isDineIn() && state.getTableNo() > 0
                ? "Hi Table " + state.getTableNo() + "! 👋"
                : "Hi there! 👋");

        for (String prompt : PROMPTS) {
            Button card = new Button(prompt);
            card.getStyleClass().add("pcard");
            card.setMaxWidth(Double.MAX_VALUE);
            card.setWrapText(true);
            card.setMinHeight(Region.USE_PREF_SIZE);
            card.setOnAction(e -> sendUserMessage(stripIcon(prompt)));
            promptGrid.getChildren().add(card);
        }

        // Rebuild the conversation so far, then follow new entries.
        for (ChatEntry entry : state.getChatLog()) {
            messageList.getChildren().add(ChatCards.render(entry, this));
        }
        showPromptCards();
        state.addChatListener(this::appendEntry);

        if (state.getQuickReplies().isEmpty()) {
            state.setQuickReplies(KopiAssistant.QUICK_DEFAULT);
        }
        showQuickReplies();
        state.addQuickReplyListener(this::showQuickReplies);

        if (!state.getChatLog().isEmpty()) {
            scrollToBottom();
        }
    }

    // ---- composer -----------------------------------------------------------------

    @FXML
    private void onSend(ActionEvent event) {
        String text = messageInput.getText() == null ? "" : messageInput.getText().trim();
        if (text.isEmpty()) {
            messageInput.requestFocus();
            return;
        }
        if (text.length() > MAX_MESSAGE_LENGTH) {
            Dialogs.warn("Message too long", "Please keep messages under " + MAX_MESSAGE_LENGTH + " characters.");
            return;
        }
        messageInput.clear();
        sendUserMessage(text);
    }

    private boolean listening;

    private my.edu.taylors.ap.ui.screens.util.VoiceInput.Session voice;
    private String micStyleBefore = "";
    private String micPromptBefore = "";

    /** Mic button: tap once to start listening, tap again to stop and put the words in the message box. */
    @FXML
    private void onMic(ActionEvent event) {
        if (busy) {
            return;
        }
        if (listening) {
            stopListening();
            return;
        }
        if (!my.edu.taylors.ap.ui.screens.util.VoiceInput.isSupported()) {
            Dialogs.info("Voice ordering",
                    "Voice input works on Windows only. Please type your message instead.");
            messageInput.requestFocus();
            return;
        }
        try {
            voice = my.edu.taylors.ap.ui.screens.util.VoiceInput.start();
        } catch (java.io.IOException ex) {
            Dialogs.info("Voice ordering", "The microphone didn't work. Check that Windows allows apps to use the "
                    + "microphone, then try again.");
            return;
        }
        listening = true;
        micStyleBefore = micButton.getStyle();
        micPromptBefore = messageInput.getPromptText();
        micButton.setStyle(micStyleBefore + "-fx-background-color: #e8a29b; -fx-text-fill: white;");
        messageInput.setPromptText("Listening... tap the mic again to stop");
    }

    private void stopListening() {
        var session = voice;
        voice = null;
        micButton.setDisable(true);
        messageInput.setPromptText("Working out what you said...");
        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return session.stop();
            }
        };
        Runnable done = () -> {
            listening = false;
            micButton.setDisable(false);
            micButton.setStyle(micStyleBefore);
            messageInput.setPromptText(micPromptBefore);
        };
        task.setOnSucceeded(e -> {
            done.run();
            String heard = task.getValue();
            if (heard == null || heard.isBlank()) {
                Dialogs.info("Voice ordering", "I didn't hear anything. Please try again, or type your message.");
            } else {
                messageInput.setText(heard);
                messageInput.requestFocus();
                messageInput.positionCaret(heard.length());   // check it, then press send
            }
        });
        task.setOnFailed(e -> {
            done.run();
            Dialogs.info("Voice ordering", "The microphone didn't work. Check that Windows allows apps to use the "
                    + "microphone, then try again.");
        });
        Thread thread = new Thread(task, "lys-kopi-voice");
        thread.setDaemon(true);
        thread.start();
    }

    // ---- public API used by the screens and chat cards ------------------------------

    /** Posts a customer message and, after a short pause, LYS Kopi AI's answer. */
    public void sendUserMessage(String text) {
        if (text == null || text.isBlank() || busy) {
            return;
        }
        boolean noteChip = assistant.isNoteChip(text);
        assistant.noteAllergiesFrom(text);        // remember allergies said in free chat
        if (!noteChip) {
            state.setPendingNoteItem(null);       // the "any request?" moment has passed
        }
        if (!noteChip && state.pendingNoteItem() != null && isConfirmText(text)) {
            state.appendChat(new ChatEntry.User(text.trim()));
            apply(assistant.noteReminder());      // pick a request (or "No request") before ordering
            return;
        }
        state.appendChat(new ChatEntry.User(text.trim()));
        HBox typing = ChatCards.typingRow();
        messageList.getChildren().add(typing);
        scrollToBottom();
        setBusy(true);

        if (useRealAi(text)) {
            askRealAi(text.trim(), typing);
            return;
        }

        PauseTransition think = new PauseTransition(Duration.millis(400));
        think.setOnFinished(e -> {
            messageList.getChildren().remove(typing);
            KopiAssistant.Reply reply;
            try {
                reply = assistant.reply(text);
            } catch (RuntimeException ex) {
                Dialogs.error("LYS Kopi AI", "Sorry, something went wrong while answering.", ex);
                reply = new KopiAssistant.Reply(
                        List.of(new ChatEntry.Bot("Sorry, I couldn't handle that. Please try again.")), null);
            }
            apply(reply);
            cartPillVersion = state.getCartVersion();   // the reply already has the cart card
            setBusy(false);
        });
        think.play();
    }

    private static boolean isConfirmText(String text) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        return t.equals("confirm order") || t.equals("confirm") || t.startsWith("confirm my order");
    }

    /** Free chat goes to the real agent; the UI's own buttons (confirm, tell me about) keep their cards. */
    private boolean useRealAi(String text) {
        if (!state.hasAi() || state.isAwaitingAllergyCheck() || assistant.isNoteChip(text)
                || assistant.isOrderText(text) || assistant.isServiceModeText(text)) {      // clear orders ("i want milo ais") go into the app cart
            return false;
        }
        String t = text.trim().toLowerCase(Locale.ROOT);
        return !(t.equals("confirm order") || t.equals("confirm") || t.startsWith("confirm my order")
                || t.startsWith("tell me about "));
    }

    /**
     * What the AI cannot see by itself: dishes added with + in the app, notes, the app cart and allergies.
     * It is added after the customer's words, and the customer never sees it.
     */
    private String appInfoForAi() {
        List<String> hints = state.drainAiHints();
        StringBuilder info = new StringBuilder("\n\n(App info, not typed by the customer: ");
        if (state.isDineIn() && state.getTableNo() > 0) {
            info.append("They are dining in at table ").append(state.getTableNo()).append(" with ")
                    .append(state.getPax()).append(" people, so never ask for the table number. ");
        } else if (!state.isDineIn()) {
            info.append("They chose takeaway. ");
        }
        if (!hints.isEmpty()) {
            info.append(String.join("; ", hints)).append(". ");
        }
        if (state.cartCount() > 0) {
            List<String> lines = new java.util.ArrayList<>();
            for (var line : state.cartLines()) {
                lines.add(line.quantity() + " x " + line.item().name() + (line.hasNote() ? " (" + line.note() + ")" : ""));
            }
            info.append("The app cart now has: ").append(String.join(", ", lines))
                    .append(" - not sent to the kitchen yet. ");
        }
        if (!state.getAllergies().isEmpty()) {
            info.append("Allergies the table told us: ").append(String.join(", ", state.getAllergies())).append(". ");
        }
        return info.append("Do not add these again unless the customer asks.)").toString();
    }

    private int cartPillVersion = -1;

    /** Shows the cart card (with its View button) when the cart changed since it was last shown. */
    private void showCartButton() {
        ChatEntry pill = assistant.cartPillIfAny();
        if (pill != null && state.getCartVersion() != cartPillVersion) {
            state.appendChat(pill);
        }
        cartPillVersion = state.getCartVersion();
    }

    private void askRealAi(String text, HBox typing) {
        String customer = state.sessionId();
        String message = text + appInfoForAi();
        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return state.ai().chat(customer, message);
            }
        };
        task.setOnSucceeded(e -> {
            messageList.getChildren().remove(typing);
            String answer = task.getValue();
            state.appendChat(new ChatEntry.Bot(answer == null || answer.isBlank()
                    ? "Sorry, I have no answer for that. Please try again." : answer.trim()));
            state.syncPlacedOrders();          // an order the AI placed now shows in the UI
            showCartButton();                  // the "view cart" card, so they can open and edit the order
            state.setQuickReplies(KopiAssistant.QUICK_DEFAULT);
            setBusy(false);
        });
        task.setOnFailed(e -> {
            messageList.getChildren().remove(typing);
            System.err.println("LYS Kopi AI error: " + task.getException());
            state.appendChat(new ChatEntry.Bot(AiErrors.forCustomer(task.getException())));
            setBusy(false);
        });
        Thread worker = new Thread(task, "lys-kopi-ai");
        worker.setDaemon(true);
        worker.start();
    }

    /** Adds a dish from any card (menu, picks, suggestions) with stock and allergy checks. */
    public void addItem(MenuItem item) {
        List<String> conflicts = state.conflicts(item);
        if (!conflicts.isEmpty()) {
            ButtonType addAnyway = new ButtonType("Add anyway", ButtonBar.ButtonData.OK_DONE);
            ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
            Optional<ButtonType> answer = Dialogs.ask("Allergy warning",
                    item.name() + " contains " + String.join(", ", conflicts)
                            + ", which your table is avoiding. Add it anyway? (Please also tell our staff.)", addAnyway, cancel);
            if (answer.isEmpty() || answer.get() != addAnyway) {
                return;
            }
        }
        String limit = state.limitWarning(item, state.cartQuantity(item) + 1);
        if (limit != null) {
            Dialogs.warn("Order limit", limit);
            return;
        }
        if (!state.addToCart(item, 1)) {
            int left = Math.max(0, state.stockLeft(item));
            Dialogs.warn("Not enough stock", left == 0
                    ? item.name() + " is sold out for now."
                    : "Only " + left + " " + item.name() + " left.");
            return;
        }
        apply(assistant.itemAdded(item));
        cartPillVersion = state.getCartVersion();   // the reply already has the cart card
    }

    /** 💬 on a dish card. */
    public void askAbout(MenuItem item) {
        sendUserMessage("Tell me about " + item.name());
    }

    /** "Send to kitchen" on the Check-your-order card. */
    public void sendToKitchen() {
        if (state.pendingNoteItem() != null) {
            apply(assistant.noteReminder());      // pick a request (or "No request") before ordering
            return;
        }
        try {
            apply(assistant.sendToKitchen(Instant.now()));
            my.edu.taylors.ap.ui.screens.util.Fireworks.play(chatPanel);
        } catch (IllegalStateException e) {
            Dialogs.warn("Can't send yet", e.getMessage());
        }
    }

    /** "Cancel (Ns)" on the Order-sent card. */
    public void cancelOrder(String orderId) {
        apply(assistant.cancelOrder(orderId, Instant.now()));
    }

    public void focusInput() {
        messageInput.requestFocus();
    }

    /** "View" on an order pill / "Edit" on a check card. */
    static void openOrderPage() {
        SceneNavigator navigator = SceneNavigator.get();
        if (navigator.getCurrent() != Route.ORDER_PAGE) {
            navigator.replace(Route.ORDER_PAGE);
        }
    }

    // ---- rendering ----------------------------------------------------------------

    private void apply(KopiAssistant.Reply reply) {
        for (ChatEntry entry : reply.entries()) {
            state.appendChat(entry);
        }
        if (reply.quickReplies() != null) {
            state.setQuickReplies(reply.quickReplies());
        }
    }

    private void appendEntry(ChatEntry entry) {
        messageList.getChildren().add(ChatCards.render(entry, this));
        showPromptCards();
        scrollToBottom();
    }

    private void showPromptCards() {
        boolean fresh = state.getChatLog().isEmpty();
        promptGrid.setVisible(fresh);
        promptGrid.setManaged(fresh);
    }

    private void showQuickReplies() {
        quickReplies.getChildren().clear();
        for (String quick : state.getQuickReplies()) {
            Button chip = new Button(quick);
            chip.getStyleClass().add("qr");
            if (stripIcon(quick).equals("Confirm order")) {
                chip.getStyleClass().add("qr-primary");
            }
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setOnAction(e -> onQuickReply(quick));
            quickReplies.getChildren().add(chip);
        }
    }

    private void onQuickReply(String quick) {
        String text = stripIcon(quick);
        if (text.equals(KopiAssistant.SEE_MENU)) {
            if (SceneNavigator.get().getCurrent() != Route.MAIN_PAGE) {
                SceneNavigator.get().replace(Route.MAIN_PAGE);
            }
            return;
        }
        sendUserMessage(text);
    }

    private void setBusy(boolean value) {
        busy = value;
        sendButton.setDisable(value);
    }

    private void scrollToBottom() {
        Platform.runLater(() -> {
            thread.layout();
            threadScroll.setVvalue(threadScroll.getVmax());
        });
    }

    /** "🍽️ Recommend me something" → "Recommend me something". */
    static String stripIcon(String label) {
        int space = label.indexOf(' ');
        if (space > 0 && !Character.isLetterOrDigit(label.codePointAt(0))) {
            return label.substring(space + 1).trim();
        }
        return label;
    }

    /** Exposed for screens that want to show the panel's root. */
    public Node getRoot() {
        return chatPanel;
    }
}
