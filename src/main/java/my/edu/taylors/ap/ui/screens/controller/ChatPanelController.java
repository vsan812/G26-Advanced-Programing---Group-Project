// AI-ASSISTED: Claude Code, 2026-12-16
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-12
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import my.edu.taylors.ap.scenario.common.StructuredResult;
import my.edu.taylors.ap.scenario.mine.MyKopitiamInputGuardrail;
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
import my.edu.taylors.ap.ui.screens.util.InputScreening;
import my.edu.taylors.ap.ui.screens.util.TraceWindow;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;

/**
 * LYS Kopi AI panel (frames 4–10). The conversation is stored in {@code AppState.chatLog},
 * so it is rebuilt unchanged when the customer switches between the Menu and Order pages.
 */
public class ChatPanelController {

    static final String QUILLMARK = "generated";

    /** MCP bonus chip: asks the AI to save the receipt with its write_file tool (the app itself writes nothing). */
    static final String SAVE_RECEIPT_CHIP = "🧾 Save my receipt";

    /** Prompt cards in the welcome block (frame 4); hidden once the conversation starts. */
    private static final List<String> PROMPTS = List.of(
            "🍽 Recommend me something",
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
    @FXML private Button promoButton;
    @FXML private TextField messageInput;
    @FXML private Button sendButton;
    @FXML private Button extractButton;

    private final AppState state = AppState.get();
    private final KopiAssistant assistant = new KopiAssistant(state);
    private boolean busy;
    /** The AI request running now (chat or Extract), so the send button can stop it (B6: Cancel works). */
    private Task<?> runningAi;
    private HBox runningTyping;
    private static final java.util.regex.Pattern ASKS_FOR_SUGGESTION = java.util.regex.Pattern.compile(
            "recommend|suggest|what (can|should) i (eat|have|order|get)|anything (i can|for me)|options|menu");
    /** Allergies already announced in this chat, so the note is only shown when they change. */
    private java.util.Set<String> allergiesShown = new java.util.LinkedHashSet<>();

    /** Customer-facing version of a Quote/StructuredResult summary: strips internal rule-ID labels
     like "(K3)" and "(K4, rounded to 5 sen)" so customers see plain totals. The trace/logs still
     keep the full labelled text from Quote.describe() - only this display copy is stripped. */
    private static String forCustomer(String summary) {
        return summary.replaceAll("\\s*\\(K\\d+[^)]*\\)", "");
    }

    @FXML
    private void initialize() {
        // Gift button: promotions and house rules for customers (replaces the microphone).
        javafx.scene.shape.SVGPath gift = new javafx.scene.shape.SVGPath();
        gift.setContent("M3 8.5h7.9v3.6H3z M13.1 8.5H21v3.6h-7.9z M4.3 13.3h6.6V21H4.3z M13.1 13.3h6.6V21h-6.6z "
                + "M12 8C10.6 5.2 7.2 4.4 6.6 6.2 6.1 7.7 8.4 8.3 12 8z M12 8c1.4-2.8 4.8-3.6 5.4-1.8.5 1.5-1.8 2.1-5.4 1.8z");
        gift.getStyleClass().add("round-icon");
        promoButton.setText("");
        promoButton.setGraphic(gift);
        promoButton.setTooltip(new javafx.scene.control.Tooltip("Promotions and house rules"));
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

        // Allergies set with the "Set allergies" button or typed in chat: show them in the chat (after the
        // customer's own message) so the customer, the AI and the staff all see the same list.
        allergiesShown = new java.util.LinkedHashSet<>(state.getAllergies());
        state.addAllergyListener(() -> Platform.runLater(this::announceAllergies));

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
        state.addOrderListener(() -> Platform.runLater(this::showQuickReplies));   // receipt chip after a new order

        if (!state.getChatLog().isEmpty()) {
            scrollToBottom();
        }
    }

    // ---- agent trace / data window (for the tutor demo) ---------------------------

    @FXML
    private void onTrace(ActionEvent event) {
        TraceWindow.show(chatPanel.getScene() == null ? null : chatPanel.getScene().getWindow());
    }

    // ---- composer -----------------------------------------------------------------

    @FXML
    private void onSend(ActionEvent event) {
        if (runningAi != null) {
            if (event != null && event.getSource() == sendButton) {
                stopAi();                      // the button shows "■" while the AI is answering
            }
            return;                            // Enter while busy does nothing
        }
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

    @FXML
    private void onExtract(ActionEvent event) {
        if (!state.hasStructured()) {
            Dialogs.info("Not available", "Structured order extraction is not connected in this session.");
            return;
        }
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
        runStructuredFlow(text);
    }

    private void runStructuredFlow(String text) {
        state.appendChat(new ChatEntry.User("[Extract order] " + text));
        HBox typing = ChatCards.typingRow();
        messageList.getChildren().add(typing);
        scrollToBottom();
        setBusy(true);
        String customer = state.sessionId();

        // The UI already knows dine-in/table from the seating screen - tell the extractor so the
        // customer never has to repeat it.
        String context = state.isDineIn() && state.getTableNo() > 0
                ? text + "\n(Already seated at table " + state.getTableNo() + ", dine in.)"
                : text + "\n(This is a takeaway order.)";

        Task<StructuredResult> task = new Task<>() {
            @Override
            protected StructuredResult call() throws Exception {
                return state.structured().run(customer, context);
            }
        };
        runningAi = task;
        runningTyping = typing;
        setBusy(true);                         // shows the Stop button

        task.setOnSucceeded(e -> {
            runningAi = null;
            messageList.getChildren().remove(typing);
            StructuredResult result = task.getValue();
            state.appendChat(new ChatEntry.Bot(forCustomer(result.summary())));   // <-- wrapped here
            setBusy(false);
            if (result.committable()) {
                ButtonType ok = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
                ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
                Optional<ButtonType> answer = Dialogs.ask("Confirm order", forCustomer(result.summary()), ok, cancel);  // <-- and here
                if (answer.isPresent() && answer.get() == ok) {
                    runCommit(result);
                } else {
                    state.appendChat(new ChatEntry.Bot("Not committed."));
                }
            }
        });
        task.setOnFailed(e -> {
            runningAi = null;
            messageList.getChildren().remove(typing);
            state.appendChat(new ChatEntry.Bot(AiErrors.forCustomer(task.getException())));
            setBusy(false);
        });
        Thread worker = new Thread(task, "lys-kopi-extract");
        worker.setDaemon(true);
        worker.start();

        task.setOnFailed(e -> {
            messageList.getChildren().remove(typing);
            Throwable error = task.getException();
            if (state.hasTrace()) {
                state.trace().log("error", java.util.Map.of("where", "structured", "error", String.valueOf(error)));
            }
            state.appendChat(new ChatEntry.Bot(AiErrors.forCustomer(error)));
            setBusy(false);
        });
    }

    private void runCommit(my.edu.taylors.ap.scenario.common.StructuredResult result) {
        setBusy(true);
        Task<String> commitTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                return result.commit().call();
            }
        };
        commitTask.setOnSucceeded(e -> {
            String placed = commitTask.getValue() == null ? "" : commitTask.getValue();
            state.syncPlacedOrders();                       // the new order now shows in the app (receipt, cancel)
            java.util.regex.Matcher id = java.util.regex.Pattern.compile("KO-\\d{4}").matcher(placed);
            if (id.find()) {
                // Same "Order sent" card and message as the cart's Confirm order, so both paths look alike.
                String orderId = id.group();
                TraceWindow.note("app.order.placed", "orderId", orderId, "by", "extract (structured output)");
                state.appendChat(new ChatEntry.Tools(List.of("quoteOrder", "placeOrder")));
                state.appendChat(new ChatEntry.OrderSent(orderId));
                state.appendChat(new ChatEntry.Bot("Done! Order **" + orderId + "** is confirmed and in the kitchen."
                        + " You can cancel within " + AppState.CANCEL_WINDOW.toMinutes()
                        + " minutes. If anyone has a food allergy, please tell our staff. Anything else?"));
            } else {
                // no order id: placeOrder answered something else (e.g. a house-rule reminder), show it as it is
                state.appendChat(new ChatEntry.Bot(forCustomer(placed)));
            }
            setBusy(false);
        });
        commitTask.setOnFailed(e -> {
            state.appendChat(new ChatEntry.Bot(AiErrors.forCustomer(commitTask.getException())));
            setBusy(false);
        });
        Thread worker = new Thread(commitTask, "lys-kopi-commit");
        worker.setDaemon(true);
        worker.start();

        commitTask.setOnFailed(e -> {
            Throwable error = commitTask.getException();
            if (state.hasTrace()) {
                state.trace().log("error", java.util.Map.of("where", "structured.commit", "error", String.valueOf(error)));
            }
            state.appendChat(new ChatEntry.Bot(AiErrors.forCustomer(error)));
            setBusy(false);
        });
    }

    /** Gift button: shows the promotions and house rules (K1-K5) in the chat, without asking the AI. */
    @FXML
    private void onPromo(ActionEvent event) {
        state.appendChat(new ChatEntry.User("Promotions and house rules"));
        state.appendChat(new ChatEntry.Bot("Here are our promotions and house rules. **On now** marks the ones"
                + " that apply right now."));
        state.appendChat(new ChatEntry.HouseRules());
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
            assistant.applyTypedNotes(text);      // "teh tarik i want less sweet" -> note on that cart line
        }
        if (!noteChip) {
            state.setPendingNoteItem(null);       // the "any request?" moment has passed
        }
        // "Confirm order", "send", "sent to kitchen": send the app cart now. With an empty app cart the order is
        // the AI's own quote, so "confirm" goes to the AI and it calls placeOrder itself.
        if (isConfirmText(text) && (state.cartCount() > 0 || !state.hasAi())) {
            TraceWindow.note("app.handled", "by", "app (confirm, not sent to the AI)", "text", clip(text));
            state.appendChat(new ChatEntry.User(text.trim()));
            state.setAwaitingAllergyCheck(false);
            if (state.cartCount() == 0) {
                apply(assistant.reply("send"));   // "There's nothing to send"
                return;
            }
            if (!isSendText(text)) {
                // "Confirm order": check the cart against the table's allergies first.
                boolean conflict = false;
                for (var line : state.cartLines()) {
                    if (!state.conflicts(line.item()).isEmpty()) {
                        conflict = true;
                    }
                }
                if (conflict || !state.allergiesKnown()) {
                    // a dish lists an allergen they avoid (or we don't know yet): show the warning / question and
                    // the check card; the card's "Send to kitchen" button sends it
                    apply(assistant.reply("confirm order"));
                    return;
                }
                // allergies known and nothing conflicts: say so and send at once (one tap, no extra card)
                state.appendChat(new ChatEntry.Bot(state.getAllergies().isEmpty()
                        ? "No allergies noted for your table, so I'm sending your order now. Please tell our staff "
                                + "if anyone has a food allergy."
                        : "Checked your order against your table's allergies (**" + String.join(", ", state.getAllergies())
                                + "**): none of these dishes lists them. Sending it now; please still confirm with our staff."));
            }
            sendToKitchen();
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

        // The app is about to handle this itself: run the input guardrails first so an attack hidden in an
        // order sentence is blocked (and traced as guardrail.input) before it reaches the cart.
        if (state.hasAi()) {
            Optional<String> blocked = InputScreening.blockedMessage(text);
            if (blocked.isPresent()) {
                messageList.getChildren().remove(typing);
                apply(new KopiAssistant.Reply(List.of(new ChatEntry.Bot(blocked.get())), null));
                setBusy(false);
                return;
            }
        }
        TraceWindow.note("app.handled", "by", "app (cart / buttons, not sent to the AI)", "text", clip(text));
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

    /** Shows the table's allergy list in the chat whenever it changes. */
    private void announceAllergies() {
        java.util.Set<String> now = new java.util.LinkedHashSet<>(state.getAllergies());
        if (now.equals(allergiesShown)) {
            return;
        }
        allergiesShown = now;
        TraceWindow.note("app.allergies", "allergies", now.isEmpty() ? "none" : String.join(", ", now));
        state.appendChat(new ChatEntry.Bot(now.isEmpty()
                ? "Allergy list cleared for your table."
                : "⚠ Noted: your table is avoiding **" + String.join(", ", now) + "**. I'll warn you if anything you "
                        + "order contains them and suggest something else, and I'll check again before your order is "
                        + "sent. Please also tell our staff."));
    }

    private static final java.util.regex.Pattern MONEY_LINE = java.util.regex.Pattern.compile(
            "(?im)^[ \\t*\\-]*(?:subtotal|total)\\b.*$");

    /** Makes the "Subtotal: RM.." and "Total: RM.." lines bold, whatever the AI wrote (no dashes or bullets). */
    static String boldTotals(String text) {
        return MONEY_LINE.matcher(text).replaceAll(m -> {
            String line = m.group().replace("*", "").replaceFirst("^[ \\t\\-]+", "").trim();
            return java.util.regex.Matcher.quoteReplacement("**" + line + "**");
        });
    }

    private static String clip(String text) {
        String t = text == null ? "" : text.trim();
        return t.length() > 120 ? t.substring(0, 120) + "..." : t;
    }

    private static boolean isConfirmText(String text) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        t = t.replaceAll("^[^a-z]+", "");          // the "✅ Confirm order" chip
        return t.equals("confirm order") || t.equals("confirm") || t.startsWith("confirm my order")
                || isSendText(text);
    }

    /** "send", "sent to kitchen", "yes send it", "place my order please" ... the customer wants it sent now. */
    private static boolean isSendText(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
        return t.matches("^((yes|ya|yeah|ok|okay|pls|please|can you|can u|go|now) )*(send|sent|place|submit)"
                + "( it| that| this| my order| the order| order)?( off)?( to (the )?kitchen)?( please| pls| now| lah)?$");
    }

    /**
     * true: every typed message (orders too) goes to the real agent, so the model calls quoteOrder / placeOrder
     * itself and the trace shows the full chain, like the original app. false: plain orders such as
     * "1 milo ais" go to the app cart (input guardrail + quoteOrder by the app) without asking the model.
     */
    private static final boolean ALL_CHAT_TO_AI = true;

    /** Free chat goes to the real agent; the UI's own buttons (confirm, tell me about) keep their cards. */
    private boolean useRealAi(String text) {
        return routesToAi(state, assistant, text);
    }

    /** The routing rule of {@link #useRealAi}, without the FXML panel (so it can be unit tested). */
    static boolean routesToAi(AppState state, KopiAssistant assistant, String text) {
        if (!state.hasAi() || state.isAwaitingAllergyCheck() || assistant.isNoteChip(text) || assistant.isClosingText(text)
                || (!ALL_CHAT_TO_AI && (assistant.isOrderText(text) || assistant.isServiceModeText(text)))) {
            return false;
        }
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (state.cartCount() == 0 && isConfirmText(text)) {
            return true;                          // confirming the AI's own quote: the AI places it
        }
        return !(t.equals("confirm order") || t.equals("confirm") || t.startsWith("confirm my order")
                || t.startsWith("tell me about "));
    }

    /**
     * What the AI cannot see by itself: dishes added with + in the app, notes, the app cart and allergies.
     * It is added after the customer's words, and the customer never sees it.
     */
    private String appInfoForAi(String customerText) {
        List<String> hints = state.drainAiHints();
        // also for short follow-ups ("continue", "yes", "ok") and while something is in the cart, so the AI never
        // asks "dine-in or takeaway?" when the customer already chose a table (13 Dec: "continue" after Stop)
        boolean shortFollowUp = customerText != null && customerText.trim().split("\\s+").length <= 4
                && !ASKS_FOR_SUGGESTION.matcher(customerText.toLowerCase(java.util.Locale.ROOT)).find();
        boolean ordering = looksLikeOrder(customerText) || shortFollowUp || state.cartCount() > 0;
        StringBuilder info = new StringBuilder(MyKopitiamInputGuardrail.APP_INFO_MARKER);
        // The table/takeaway line is only added when the customer is ordering: on a plain question such as
        // "Recommend" it made the knowledge search pick table/reservation text instead of dishes.
        if (ordering && state.isDineIn() && state.getTableNo() > 0) {
            info.append("They are dining in at table ").append(state.getTableNo()).append(" with ")
                    .append(state.getPax()).append(" people, so never ask for the table number. ");
        } else if (ordering && !state.isDineIn()) {
            info.append("They chose takeaway. ");
        }
        if (!hints.isEmpty()) {
            info.append(String.join("; ", hints)).append(". ");
        }
        // MCP bonus: tell the AI the only folder the filesystem tool may write a receipt to (same folder McpSupport gets)
        if (customerText != null && customerText.toLowerCase(Locale.ROOT).contains("receipt")) {
            info.append("The receipts folder for the file tool is ")
                    .append(java.nio.file.Path.of("runtime", "exports").toAbsolutePath()).append(". ");
        }
        // the app's own menu parser knows the real codes: give them to the AI so it never guesses (B7 wrong codes)
        String codes = assistant.itemCodesHint(customerText);
        if (!codes.isEmpty()) {
            info.append("Real menu codes for the items the customer named (use exactly these in quoteOrder): ")
                    .append(codes).append(". ");
        }
        // This customer's OWN orders only (same chat, or same dine-in table), like checkOrderStatus's canSee rule.
        // No other table's orders are ever sent, so "my previous order" gets a real answer without a leak.
        List<String> mine = new java.util.ArrayList<>();
        for (var sent : state.getSentOrders()) {
            if (isOwnOrder(state, sent)) {
                List<String> items = new java.util.ArrayList<>();
                for (var line : sent.order().lines()) {
                    items.add(line.quantity() + " x " + line.item().name());
                }
                mine.add(sent.id() + " (" + sent.statusLabel() + ": " + String.join(", ", items) + ")");
            }
        }
        info.append(mine.isEmpty()
                ? "This customer has not placed any order yet at this table. "
                : "This customer's own orders: " + String.join("; ", mine) + ". ");
        if (state.cartCount() > 0) {
            List<String> lines = new java.util.ArrayList<>();
            for (var line : state.cartLines()) {
                lines.add(line.quantity() + " x " + line.item().name() + (line.hasNote() ? " (" + line.note() + ")" : ""));
            }
            info.append("The app cart now has: ").append(String.join(", ", lines))
                    .append(" - not sent to the kitchen yet. ");
        }
        if (!state.getAllergies().isEmpty()) {
            info.append("Allergies the table told us: ").append(String.join(", ", state.getAllergies()))
                    .append(". Check every item they order or ask about with getAllergens. If an item contains one of ")
                    .append("these, warn them, suggest removing it or a similar menu item without it, and tell them ")
                    .append("to confirm with our staff. Never call an item safe or allergen-free: say our records do ")
                    .append("not list that allergen for it. ");
            // "Recommend": give the AI the real list, so it never invents codes or allergens (13 Dec trace seq 409:
            // it said Nasi Lemak Biasa has no peanut - it does - and used made-up codes)
            if (ASKS_FOR_SUGGESTION.matcher(customerText.toLowerCase(java.util.Locale.ROOT)).find()) {
                List<String> ok = new java.util.ArrayList<>();
                for (var item : state.getMenu()) {
                    if (state.stockLeft(item) != 0 && state.conflicts(item).isEmpty()) {
                        ok.add(item.name() + " (" + item.code() + ")");
                    }
                }
                info.append(ok.isEmpty()
                        ? "No menu item avoids all of these allergens in our records. "
                        : "Menu items whose recorded allergens do not include any of these (recommend only from this "
                                + "list, with these exact codes): " + String.join(", ", ok) + ". ");
            }
        }
        if (info.length() <= MyKopitiamInputGuardrail.APP_INFO_MARKER.length()) {
            return "";                                   // nothing the AI needs to know: send the customer's words alone
        }
        return info.append("Do not add these again unless the customer asks.)").toString();
    }

    /** This customer's own order: same chat, or same dine-in table (checkOrderStatus's canSee rule). */
    static boolean isOwnOrder(AppState state, my.edu.taylors.ap.ui.screens.model.SentOrder sent) {
        boolean sameChat = sent.owner().equals(state.sessionId());
        boolean sameTable = state.isDineIn() && state.getTableNo() > 0 && sent.dineIn()
                && sent.order().tableNo() == state.getTableNo();
        return sameChat || sameTable;
    }

    /** The newest order of this customer that is not cancelled, for the "Save my receipt" chip. */
    static Optional<String> latestOwnOrderId(AppState state) {
        List<my.edu.taylors.ap.ui.screens.model.SentOrder> sent = state.getSentOrders();
        for (int i = sent.size() - 1; i >= 0; i--) {
            if (isOwnOrder(state, sent.get(i)) && !sent.get(i).isCancelled()) {
                return Optional.of(sent.get(i).id());
            }
        }
        return Optional.empty();
    }

    /** The words the receipt chip sends, exactly as if the customer typed them. */
    static String receiptRequest(String orderId) {
        return "save my receipt for " + orderId;
    }

    /**
     * Shown only when there is an own order and the text would really reach the AI (not offline, not while the
     * allergy question waits), because only the AI's MCP write_file tool saves the file.
     */
    static Optional<String> receiptChipRequest(AppState state, KopiAssistant assistant) {
        return latestOwnOrderId(state).map(ChatPanelController::receiptRequest)
                .filter(text -> routesToAi(state, assistant, text));
    }

    /** True when the words look like an order or a change to one (so the AI needs the table / takeaway info). */
    private static boolean looksLikeOrder(String text) {
        String t = text == null ? "" : text.toLowerCase(java.util.Locale.ROOT);
        return t.matches(".*\\d.*")
                || t.matches(".*\\b(want|order|add|give|get|have|take|bring|another|more|one|two|three|confirm|send)\\b.*");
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
        // remember what existed before this answer, to see what the AI's tools did during it
        state.syncPlacedOrders();
        final int sentBefore = state.getSentOrders().size();
        final String quoteBefore = state.latestQuoteRef();
        String message = text + appInfoForAi(text);
        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return state.ai().chat(customer, message);
            }
        };
        runningAi = task;
        runningTyping = typing;
        setBusy(true);                         // shows the Stop button
        task.setOnSucceeded(e -> {
            runningAi = null;
            messageList.getChildren().remove(typing);
            String answer = task.getValue();
            state.appendChat(new ChatEntry.Bot(answer == null || answer.isBlank()
                    ? "Sorry, I have no answer for that. Please try again." : boldTotals(answer.trim())));
            state.syncPlacedOrders();          // an order the AI placed now shows in the UI
            var sent = state.getSentOrders();
            if (sent.size() > sentBefore) {
                // the AI placed the order itself (placeOrder): same "Order sent" card as the app, with Cancel
                String orderId = sent.get(sent.size() - 1).id();
                state.clearCart();
                state.appendChat(new ChatEntry.OrderSent(orderId));
                TraceWindow.note("app.order.shown", "orderId", orderId, "by", "AI placeOrder");
                state.setQuickReplies(KopiAssistant.QUICK_AFTER_SEND);
            } else if (!state.latestQuoteRef().equals(quoteBefore) && state.loadCartFromLatestQuote()) {
                // the AI quoted (quoteOrder): show that quote in the cart, then "Confirm order" sends it
                TraceWindow.note("app.cart.from_quote", "quote", state.latestQuoteRef(), "by", "AI quoteOrder");
                showCartButton();
                state.setQuickReplies(KopiAssistant.QUICK_AFTER_ORDER);
            } else {
                showCartButton();              // the "view cart" card, so they can open and edit the order
                state.setQuickReplies(KopiAssistant.QUICK_DEFAULT);
            }
            setBusy(false);
        });
        task.setOnFailed(e -> {
            runningAi = null;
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
        state.setPendingNoteItem(null);           // adjustments are optional
        try {
            apply(assistant.sendToKitchen(Instant.now()));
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
        if (receiptChipRequest(state, assistant).isPresent()) {
            Button receipt = new Button(SAVE_RECEIPT_CHIP);
            receipt.getStyleClass().add("qr");
            receipt.setMinWidth(Region.USE_PREF_SIZE);
            receipt.setOnAction(e -> {
                // the latest order id at click time; same path as a typed message (sendUserMessage -> AI)
                Optional<String> request = receiptChipRequest(state, assistant);
                if (request.isPresent()) {
                    sendUserMessage(request.get());
                } else {
                    showQuickReplies();       // no longer available (order cancelled, AI offline): hide it
                }
            });
            quickReplies.getChildren().add(receipt);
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
        boolean canStop = value && runningAi != null;
        // while the AI is answering, the send button becomes a Stop button
        sendButton.setDisable(value && !canStop);
        sendButton.setText(canStop ? "■" : "➤");
        sendButton.getStyleClass().remove("stopping");
        if (canStop) {
            sendButton.getStyleClass().add("stopping");
        }
        sendButton.setTooltip(canStop ? new javafx.scene.control.Tooltip("Stop the answer") : null);
    }

    /** Stop button: cancels the running AI Task. A late answer is thrown away, so it never appears. */
    private void stopAi() {
        Task<?> task = runningAi;
        if (task == null) {
            return;
        }
        runningAi = null;
        task.cancel(true);
        if (runningTyping != null) {
            messageList.getChildren().remove(runningTyping);
            runningTyping = null;
        }
        TraceWindow.note("app.cancelled", "by", "customer pressed Stop");
        state.appendChat(new ChatEntry.Bot("Stopped. You can type a new message."));
        setBusy(false);
    }

    private void scrollToBottom() {
        Platform.runLater(() -> {
            thread.layout();
            threadScroll.setVvalue(threadScroll.getVmax());
        });
    }

    /** "🍽 Recommend me something" → "Recommend me something". */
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
