// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;
import java.util.Optional;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.model.OrderDraft;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.Receipts;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/**
 * Figma frames 11–13 – receipt: "Thank you! Your order is successful!" for dine in (11) and
 * takeaway (12), or "Order cancelled" (13), with the order ID ticket, how to pay and the bill.
 */
public class ReceiptController {

    /** Card payment needs at least RM10 ("Card (RM10+)"). */
    private static final int CARD_MIN_SEN = 1000;
    /** Below this width the two columns stack. */
    private static final double SIDE_BY_SIDE_MIN = 820;
    private static final double LEFT_WIDTH = 442;
    private static final double RIGHT_WIDTH = 575;
    private static final String PAY_NOTE =
            "Pay at the counter with your order ID. Open daily 7:00 am – 10:00 pm (kitchen closes 9:30 pm).";

    @FXML private VBox receiptRoot;
    @FXML private HBox topBar;
    @FXML private TopBarController topBarController;
    @FXML private ScrollPane receiptScroll;
    @FXML private VBox receiptPage;
    @FXML private StackPane heroStack;
    @FXML private Pane heroArt;
    @FXML private HBox pitcherHolder;
    @FXML private HBox pourLeftHolder;
    @FXML private HBox pourRightHolder;
    @FXML private HBox cupHolder;
    @FXML private VBox heroText;
    @FXML private HBox doneIconHolder;
    @FXML private Label heroTitle;
    @FXML private TextFlow heroHeadline;
    @FXML private TextFlow heroSub;
    @FXML private FlowPane opGrid;
    @FXML private VBox leftColumn;
    @FXML private VBox ticket;
    @FXML private VBox ticketTop;
    @FXML private Label ticketCaption;
    @FXML private Label ticketId;
    @FXML private Label ticketMeta;
    @FXML private Label ticketHint;
    @FXML private Button copyIdButton;
    @FXML private VBox paySection;
    @FXML private Label payAmountLabel;
    @FXML private FlowPane payMethods;
    @FXML private ToggleButton cashToggle;
    @FXML private ToggleButton duitNowToggle;
    @FXML private ToggleButton touchNGoToggle;
    @FXML private ToggleButton cardToggle;
    @FXML private Label payNote;
    @FXML private VBox statusPanel;
    @FXML private Label livePill;
    @FXML private HBox stepper;
    @FXML private Label etaLabel;
    @FXML private VBox cancelBox;
    @FXML private Label cancelText;
    @FXML private Button cancelOrderButton;
    @FXML private Region cancelBar;
    @FXML private VBox allergyNote;
    @FXML private TextFlow allergyNoteText;
    @FXML private Text allergyListText;
    @FXML private Button orderMoreButton;
    @FXML private Button printButton;
    @FXML private VBox rightColumn;
    @FXML private VBox orderedPanel;
    @FXML private Label itemsPill;
    @FXML private VBox receiptLines;
    @FXML private Label subtotalLabel;
    @FXML private Label serviceNameLabel;
    @FXML private Label serviceLabel;
    @FXML private Label roundingLabel;
    @FXML private Label totalLabel;

    private final AppState state = AppState.get();
    private final ToggleGroup payGroup = new ToggleGroup();
    private SentOrder sent;
    private boolean cancelled;
    private Timeline statusTicker;

    @FXML
    private void initialize() {
        topBarController.showBackToMenu(true);

        cashToggle.setToggleGroup(payGroup);
        duitNowToggle.setToggleGroup(payGroup);
        touchNGoToggle.setToggleGroup(payGroup);
        cardToggle.setToggleGroup(payGroup);

        placeArt(pitcherHolder, "receipt-pitcher.png", 89, 79);
        placeArt(pourLeftHolder, "receipt-pour-left.png", 98, 58);
        placeArt(pourRightHolder, "receipt-pour-right.png", 92, 78);
        placeArt(cupHolder, "receipt-cup.png", 97, 73);
        Node mascot = Images.viewOrText("mascot-large.png", 92, 92, "☕", "mascot-fallback");
        if (mascot instanceof ImageView view) {
            view.fitHeightProperty().bind(Responsive.fractionClamped(receiptRoot.heightProperty(), 0.09, 56, 92));
            view.fitWidthProperty().bind(view.fitHeightProperty());
        }
        doneIconHolder.getChildren().add(mascot);

        Optional<SentOrder> order = state.getReceiptOrder();
        if (order.isEmpty()) {
            showNoReceipt();
        } else {
            sent = order.get();
            cancelled = sent.status() == SentOrder.Status.CANCELLED;
            fill();
        }

        receiptScroll.widthProperty().addListener((obs, o, n) -> relayout());
        receiptRoot.heightProperty().addListener((obs, o, n) -> showArt());
        receiptScroll.widthProperty().addListener((obs, o, n) -> showArt());
        state.addOrderListener(() -> {
            if (sent == null) {
                return;
            }
            if (!cancelled && sent.status() == SentOrder.Status.CANCELLED) {
                cancelled = true;
                fill();
            }
            refreshStatus();     // staff pressed Prepare / Served in the admin
        });
        // Counts the cancel seconds down; stops when this screen is left.
        statusTicker = new Timeline(new KeyFrame(Duration.seconds(1), e -> refreshStatus()));
        statusTicker.setCycleCount(Animation.INDEFINITE);
        statusTicker.play();
        receiptRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                statusTicker.stop();
            }
        });
    }

    // ---- handlers -----------------------------------------------------------------

    @FXML
    private void onCopyId(ActionEvent event) {
        if (sent == null) {
            return;
        }
        try {
            ClipboardContent content = new ClipboardContent();
            content.putString(sent.id());
            Clipboard.getSystemClipboard().setContent(content);
            copyIdButton.setText("✓ Copied");
            PauseTransition back = new PauseTransition(Duration.seconds(1.5));
            back.setOnFinished(e -> copyIdButton.setText("📋 Copy ID"));
            back.play();
        } catch (RuntimeException e) {
            Dialogs.error("Copy ID", "Could not copy to the clipboard. Your ID is " + sent.id() + ".", e);
        }
    }

    @FXML
    private void onPayMethod(ActionEvent event) {
        ToggleButton chosen = (ToggleButton) payGroup.getSelectedToggle();
        if (chosen == null) {
            payNote.setText(PAY_NOTE);
            return;
        }
        String method = chosen.getText().substring(chosen.getText().indexOf(' ') + 1).replace(" (RM10+)", "");
        payNote.setText("You'll pay by " + method + ". " + PAY_NOTE);
    }

    @FXML
    private void onCancelOrder(ActionEvent event) {
        if (sent == null || !sent.canCancel(Instant.now())) {
            refreshStatus();
            return;
        }
        ButtonType yes = new ButtonType("Cancel order", ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Keep it", ButtonBar.ButtonData.CANCEL_CLOSE);
        boolean confirmed = Dialogs.ask("Cancel order " + sent.id() + "?",
                "The kitchen will not prepare this order.", yes, no)
                .filter(answer -> answer == yes).isPresent();
        if (confirmed) {
            try {
                state.cancelOrder(sent.id(), Instant.now());
            } catch (RuntimeException e) {
                Dialogs.warn("Cancel order " + sent.id(), e.getMessage());
            }
        }
        refreshStatus();
    }

    @FXML
    private void onOrderMore(ActionEvent event) {
        SceneNavigator.get().replace(Route.MAIN_PAGE);
    }

    @FXML
    private void onPrint(ActionEvent event) {
        if (sent == null) {
            return;
        }
        String text = Receipts.text(sent);
        try {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                offerCopy("No printer was found on this computer.", text);
                return;
            }
            if (job.showPrintDialog(receiptRoot.getScene().getWindow())) {
                Label page = new Label(text);
                page.getStyleClass().add("print-page");
                page.setPadding(new Insets(24));
                page.setWrapText(true);
                page.setMaxWidth(420);
                boolean printed = job.printPage(page);
                if (printed) {
                    job.endJob();
                } else {
                    job.cancelJob();
                    offerCopy("The receipt could not be printed.", text);
                }
            } else {
                job.cancelJob();
            }
        } catch (RuntimeException e) {
            Dialogs.error("Print receipt", "Printing failed. You can still show your order ID at the counter.", e);
        }
    }

    // ---- rendering ----------------------------------------------------------------

    private void fill() {
        OrderDraft order = sent.order();
        long total = order.price().totalSen();

        // hero
        heroTitle.setText(cancelled ? "Order cancelled" : "Thank you!");
        heroHeadline.setVisible(!cancelled);
        heroHeadline.setManaged(!cancelled);
        heroSub.getChildren().clear();
        if (cancelled) {
            heroSub.getChildren().add(subText("No problem – nothing was charged.", false));
        } else if (order.dineIn()) {
            heroSub.getChildren().addAll(subText("We'll bring it to ", false),
                    subText("Table " + order.tableNo(), true), subText(" when it is ready.", false));
        } else {
            heroSub.getChildren().addAll(subText("We'll call ", false),
                    subText(sent.id(), true), subText(" when it is ready.", false));
        }
        receiptRoot.getStyleClass().removeAll("cancelled");
        if (cancelled) {
            receiptRoot.getStyleClass().add("cancelled");
        }
        showArt();

        // ticket
        String time = Receipts.time(sent);
        ticketId.setText(sent.id());
        if (order.dineIn()) {
            ticketCaption.setText("Your order ID");
            ticketMeta.setText("Table " + order.tableNo() + " · " + order.pax() + " pax · Dine in · " + time);
            ticketHint.setText("Show this ID at the counter");
        } else {
            ticketCaption.setText("📦 Takeaway · your number");
            ticketMeta.setText("Placed " + time + " · we'll call this number");
            ticketHint.setText("Show number " + sent.id() + " at the counter");
        }

        // how to pay (not for a cancelled order)
        paySection.setVisible(!cancelled);
        paySection.setManaged(!cancelled);
        payAmountLabel.setText(Money.format(total));
        cardToggle.setDisable(total < CARD_MIN_SEN);
        payNote.setText(PAY_NOTE);

        // allergies the kitchen was told about (frame 12)
        boolean hasAllergies = !cancelled && !order.allergies().isEmpty();
        allergyListText.setText(String.join(", ", order.allergies()));
        allergyNote.setVisible(hasAllergies);
        allergyNote.setManaged(hasAllergies);

        // what you ordered
        int count = order.itemCount();
        itemsPill.setText(count + (count == 1 ? " item" : " items"));
        receiptLines.getChildren().clear();
        for (CartLine line : order.lines()) {
            receiptLines.getChildren().add(lineRow(line));
        }
        subtotalLabel.setText(Money.format(order.price().subtotalSen()));
        serviceNameLabel.setText(Receipts.serviceLabel(order));
        serviceLabel.setText(Money.format(order.price().serviceChargeSen()));
        roundingLabel.setText(Receipts.signed(order.price().roundingSen()));
        totalLabel.setText(Money.format(total));
        relayout();
        refreshStatus();
    }

    // ---- live order status ---------------------------------------------------------

    /**
     * Drawn icons (not emoji: emoji turn into black outlines on Windows and vanish on a dark circle).
     * 0 receipt, 1 chef hat, 2 plate, 3 tick, 4 takeaway bag. The colour comes from the CSS class step-icon.
     */
    private static Node stepIcon(int kind) {
        String shape = switch (kind) {
            case 0 -> "M6 2h12v19l-2.4-1.6L13.2 21 12 20l-1.2 1-2.4-1.6L6 21z M8.6 6.5h6.8v1.6H8.6z M8.6 10.2h6.8v1.6H8.6z M8.6 13.9h4.2v1.6H8.6z";
            case 1 -> "M7 21v-4.3C4.8 16 3.5 14 3.5 11.9c0-2.4 1.9-4.3 4.2-4.3.5 0 1 .1 1.4.3C9.7 6 10.7 5 12 5s2.3 1 2.9 2.9c.4-.2.9-.3 1.4-.3 2.3 0 4.2 1.9 4.2 4.3 0 2.1-1.3 4.1-3.5 4.8V21z M7 18.1h10v1.5H7z";
            case 2 -> "M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18z M12 6.5a5.5 5.5 0 1 1 0 11 5.5 5.5 0 1 1 0-11z M12 9a3 3 0 1 0 0 6 3 3 0 1 0 0-6z";
            case 3 -> "M4 12.5l1.8-1.8 4 4 8.4-8.4 1.8 1.8L9.8 18.3z";
            default -> "M5 8h14l-1.2 13H6.2z M9 8V7a3 3 0 0 1 6 0v1h-1.6V7a1.4 1.4 0 0 0-2.8 0v1z";
        };
        SVGPath path = new SVGPath();
        path.setContent(shape);
        path.setFillRule(FillRule.EVEN_ODD);
        path.getStyleClass().add("step-icon");
        return path;
    }

    /** Redraws the three steps, the wait banner and the cancel box from the order's current status. */
    private void refreshStatus() {
        boolean show = sent != null && !cancelled && sent.status() != SentOrder.Status.CANCELLED;
        statusPanel.setVisible(show);
        statusPanel.setManaged(show);
        if (!show) {
            return;
        }
        boolean dine = sent.dineIn();
        int current = switch (sent.status()) {
            case SENT_TO_KITCHEN -> 0;
            case PREPARING -> 1;
            default -> 2;
        };
        boolean finished = sent.status() == SentOrder.Status.READY;
        String[] names = {"Sent to kitchen", "Preparing", dine ? "Served" : "Ready"};
        stepper.getChildren().clear();
        for (int i = 0; i < 3; i++) {
            String state = finished && i == 2 ? "current" : i < current ? "done" : i == current ? "current" : "todo";
            StackPane circle = new StackPane(stepIcon(finished && i == 2 ? 3 : i == 2 && !dine ? 4 : i));
            circle.getStyleClass().addAll("step-circle", state);
            Label name = new Label(names[i]);
            name.getStyleClass().addAll("step-name", state);
            name.setMinWidth(Region.USE_PREF_SIZE);
            VBox step = new VBox(6, circle, name);
            step.setAlignment(Pos.TOP_CENTER);
            stepper.getChildren().add(step);
            if (i < 2) {
                Region line = new Region();
                line.getStyleClass().addAll("step-line", i < current ? "done" : "todo");
                HBox.setHgrow(line, Priority.ALWAYS);
                HBox.setMargin(line, new Insets(19, 6, 0, 6));
                stepper.getChildren().add(line);
            }
        }
        livePill.setText(finished ? "✓ Done" : "● Live");
        etaLabel.setText(switch (sent.status()) {
            case SENT_TO_KITCHEN -> "About 10–15 min";
            case PREPARING -> "Being cooked now – almost there";
            default -> dine ? "Served – enjoy your meal! 🎉" : "Ready – show your order ID at the counter";
        });

        long left = sent.secondsLeftToCancel(Instant.now());
        boolean canCancel = left > 0;
        cancelBox.setVisible(canCancel);
        cancelBox.setManaged(canCancel);
        if (canCancel) {
            cancelText.setText("Changed your mind? You can cancel for " + left + "s. The kitchen starts after that.");
            double window = Math.max(1, java.time.Duration.between(sent.sentAt(), sent.cancelDeadline()).toSeconds());
            double width = Math.max(0, (cancelBox.getWidth() - 28) * Math.min(1, left / window));
            cancelBar.setPrefWidth(width);
            cancelBar.setMaxWidth(width);
        }
    }

    /** "2 × Teh Tarik / D01 · RM2.80 each / ✏ less sugar ....... RM5.60" */
    private HBox lineRow(CartLine line) {
        MenuItem item = line.item();
        Node pic = Images.viewOrText(item.imageFile(), 44, 38, item.fallbackIcon(), "line-pic-fallback");
        HBox picBox = new HBox(pic);
        picBox.getStyleClass().add("rc-pic");
        picBox.setAlignment(Pos.CENTER);
        picBox.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        Label name = new Label(line.quantity() + " × " + item.name());
        name.getStyleClass().add("rc-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        Label detail = new Label(item.code() + " · " + Money.format(item.priceSen()) + " each");
        detail.getStyleClass().add("rc-detail");
        VBox info = new VBox(name, detail);
        info.getStyleClass().add("rc-info");
        if (line.hasNote()) {
            Label note = new Label("✏ " + line.note());
            note.getStyleClass().add("rc-note");
            info.getChildren().add(note);
        }
        HBox.setHgrow(info, Priority.ALWAYS);

        Label amount = new Label(Money.format(line.lineTotalSen()));
        amount.getStyleClass().add("rc-amount");
        amount.setMinWidth(Region.USE_PREF_SIZE);

        HBox row = new HBox(picBox, info, amount);
        row.getStyleClass().add("rc-line");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Text subText(String text, boolean bold) {
        Text t = new Text(text);
        t.getStyleClass().add("hero-sub-text");
        if (bold) {
            t.getStyleClass().add("hero-sub-bold");
        }
        return t;
    }

    private void showNoReceipt() {
        heroTitle.setText("No receipt yet");
        heroHeadline.setVisible(false);
        heroHeadline.setManaged(false);
        heroSub.getChildren().setAll(subText("Send an order to the kitchen first – then your receipt shows here.", false));
        opGrid.setVisible(false);
        opGrid.setManaged(false);
        heroArt.setVisible(false);
        heroArt.setManaged(false);
    }

    private static void placeArt(HBox holder, String file, double w, double h) {
        holder.getChildren().add(Images.viewOrText(file, w, h, "", "hero-art-fallback"));
    }

    /** Decorations only for a successful order and when there is enough height (as in Figma). */
    private void showArt() {
        boolean show = sent != null && !cancelled && receiptRoot.getHeight() >= Responsive.COMPACT_HEIGHT
                && receiptScroll.getWidth() >= 820;
        heroArt.setVisible(show);
        heroArt.setManaged(show);
    }

    /** Figma: 442 + 22 + 575 side by side; stacked (max 600 wide) when the window is narrow. */
    private void relayout() {
        double width = receiptScroll.getWidth() - 4;
        if (width <= 0) {
            return;
        }
        double gap = opGrid.getHgap();
        boolean sideBySide = width >= SIDE_BY_SIDE_MIN;
        double left;
        double right;
        if (sideBySide) {
            double available = Math.min(width - 2 * 16, LEFT_WIDTH + gap + RIGHT_WIDTH);
            left = Math.floor((available - gap) * (LEFT_WIDTH / (LEFT_WIDTH + RIGHT_WIDTH)));
            right = Math.floor(available - gap - left);
        } else {
            left = Math.min(600, width - 2 * 16);
            right = left;
        }
        leftColumn.setPrefWidth(left);
        leftColumn.setMaxWidth(left);
        rightColumn.setPrefWidth(right);
        rightColumn.setMaxWidth(right);
        opGrid.setPrefWrapLength(sideBySide ? left + gap + right : left);
    }

    private void offerCopy(String problem, String text) {
        ButtonType copy = new ButtonType("Copy receipt text", ButtonBar.ButtonData.OK_DONE);
        ButtonType close = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
        Optional<ButtonType> answer = Dialogs.ask("Print receipt", problem + " Copy the receipt as text instead?", copy, close);
        if (answer.isPresent() && answer.get() == copy) {
            ClipboardContent content = new ClipboardContent();
            content.putString(text);
            Clipboard.getSystemClipboard().setContent(content);
        }
    }
}
