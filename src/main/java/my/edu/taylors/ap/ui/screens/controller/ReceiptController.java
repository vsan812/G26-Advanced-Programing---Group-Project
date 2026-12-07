// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.util.Optional;

import javafx.animation.PauseTransition;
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
            if (sent != null && !cancelled && sent.status() == SentOrder.Status.CANCELLED) {
                cancelled = true;
                fill();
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
    }

    /** "2 × Teh Tarik / D01 · RM2.80 each / ✏️ less sugar ....... RM5.60" */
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
            Label note = new Label("✏️ " + line.note());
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
