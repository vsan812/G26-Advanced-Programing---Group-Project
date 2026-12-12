// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/** Figma frame 4 – customer main page: menu, AI picks, full menu and the chat panel. */
public class MainPageController {

    /** Mood chips (Figma frame 5 – "Ongoing promotion" replaced "Something sweet" from frame 4). */
    private static final List<String> MOODS = List.of(
            "🎁 Ongoing promotion", "🥜 No peanuts", "⚡ Need energy",
            "🧊 Something cold", "🥗 Light meal", "🍛 Very hungry");

    /** Below this content width the hero and picks cards stack. */
    private static final double SIDE_BY_SIDE_MIN = 720;
    /** Smallest dish card width before the grid drops a column (Figma card is 212). */
    private static final double DISH_MIN_WIDTH = 196;
    private static final int PICK_COUNT = 3;

    @FXML private VBox mainRoot;
    @FXML private HBox mainBody;
    @FXML private VBox menuColumn;
    @FXML private HBox orderTabs;
    @FXML private OrderTabsController orderTabsController;
    @FXML private ScrollPane menuScroll;
    @FXML private VBox menuContent;
    @FXML private FlowPane heroRow;
    @FXML private VBox heroCard;
    @FXML private Label greetChip;
    @FXML private HBox homeAsk;
    @FXML private HBox askAvatarHolder;
    @FXML private TextField homeInput;
    @FXML private Button askButton;
    @FXML private FlowPane moodChips;
    @FXML private Button setAllergiesButton;
    @FXML private Label allergySummary;
    @FXML private VBox picksBox;
    @FXML private HBox picksAvatarHolder;
    @FXML private Button newPicksButton;
    @FXML private ScrollPane picksScroll;
    @FXML private HBox picksRow;
    @FXML private TextField menuSearch;
    @FXML private Button clearSearchButton;
    @FXML private Label emptyMenuLabel;
    @FXML private FlowPane menuList;
    @FXML private VBox chatPanel;
    @FXML private ChatPanelController chatPanelController;

    private final AppState state = AppState.get();
    private final KopiAssistant assistant = new KopiAssistant(state);
    private List<MenuItem> currentPicks = new ArrayList<>();

    @FXML
    private void initialize() {
        orderTabsController.setActive(Route.MAIN_PAGE);
        chatPanel.prefWidthProperty().bind(
                Responsive.fractionClamped(mainRoot.widthProperty(), 0.40, 360, 620));
        chatPanel.setMinWidth(340);
        chatPanel.setMaxWidth(620);

        greetChip.setText(greeting(LocalTime.now()));
        askAvatarHolder.getChildren().add(Images.viewOrText("mascot-mug.png", 38, 38, "☕", "avatar-fallback"));
        picksAvatarHolder.getChildren().add(Images.viewOrText("mascot-mug.png", 42, 42, "☕", "avatar-fallback"));

        for (String mood : MOODS) {
            Button chip = new Button(mood);
            chip.getStyleClass().add("mood");
            chip.setMinWidth(Region.USE_PREF_SIZE);
            chip.setOnAction(e -> chatPanelController.sendUserMessage(ChatPanelController.stripIcon(mood)));
            moodChips.getChildren().add(chip);
        }

        currentPicks = assistant.picksForTimeOfDay(LocalTime.now(), PICK_COUNT, false);
        renderPicks();
        renderMenu();
        showAllergies();

        menuSearch.textProperty().addListener((obs, oldText, newText) -> {
            boolean hasText = newText != null && !newText.isEmpty();
            clearSearchButton.setVisible(hasText);
            clearSearchButton.setManaged(hasText);
            renderMenu();
        });
        menuContent.widthProperty().addListener((obs, o, n) -> relayout());
        heroCard.heightProperty().addListener((obs, o, n) -> relayout());

        // Stock labels ("Only 4") follow the cart and sent orders.
        state.addCartListener(this::renderMenu);
        state.addAllergyListener(() -> {
            showAllergies();
            currentPicks = assistant.picksForTimeOfDay(LocalTime.now(), PICK_COUNT, false);
            renderPicks();
            renderMenu();
        });
    }

    // ---- handlers -----------------------------------------------------------------

    @FXML
    private void onAsk(ActionEvent event) {
        String text = homeInput.getText() == null ? "" : homeInput.getText().trim();
        if (text.isEmpty()) {
            homeInput.requestFocus();
            return;
        }
        homeInput.clear();
        chatPanelController.sendUserMessage(text);
    }

    @FXML
    private void onNewPicks(ActionEvent event) {
        List<MenuItem> fresh = assistant.picksForTimeOfDay(LocalTime.now(), PICK_COUNT, true);
        if (fresh.isEmpty()) {
            Dialogs.info("No picks", "No dish without the allergens you set was found. Please confirm with our staff.");
            return;
        }
        currentPicks = fresh;
        renderPicks();
    }

    @FXML
    private void onClearSearch(ActionEvent event) {
        menuSearch.clear();
        menuSearch.requestFocus();
    }

    @FXML
    private void onSetAllergies(ActionEvent event) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Set allergies");
        dialog.setHeaderText("Which allergens should LYS Kopi AI avoid for your table?");
        Dialogs.style(dialog.getDialogPane());

        VBox boxes = new VBox(8);
        boxes.setPadding(new Insets(4, 8, 4, 8));
        List<CheckBox> checks = new ArrayList<>();
        // only the allergens our kitchen's menu records (menu.json), plus any the table already chose
        Set<String> inMenu = new LinkedHashSet<>();
        for (String known : AppState.KNOWN_ALLERGENS) {
            boolean listed = state.getAllergies().contains(known);
            for (MenuItem m : state.getMenu()) {
                listed |= m.allergens().contains(known);
            }
            if (listed) {
                inMenu.add(known);
            }
        }
        for (String allergen : inMenu) {
            CheckBox check = new CheckBox(allergen);
            check.setSelected(state.getAllergies().contains(allergen));
            checks.add(check);
            boxes.getChildren().add(check);
        }
        dialog.getDialogPane().setContent(boxes);
        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == save) {
            Set<String> chosen = new LinkedHashSet<>();
            for (CheckBox check : checks) {
                if (check.isSelected()) {
                    chosen.add(check.getText());
                }
            }
            state.setAllergies(chosen);
        }
    }

    // ---- rendering ----------------------------------------------------------------

    private void renderPicks() {
        picksRow.getChildren().clear();
        for (MenuItem item : currentPicks) {
            picksRow.getChildren().add(MenuCards.pickCard(item, chatPanelController::addItem));
        }
        picksScroll.setHvalue(0);
    }

    private void renderMenu() {
        menuList.getChildren().clear();
        List<MenuItem> items = state.search(menuSearch.getText());
        for (MenuItem item : items) {
            menuList.getChildren().add(MenuCards.dishCard(item, state.allergenLine(item), state.conflicts(item),
                    chatPanelController::addItem, chatPanelController::askAbout));
        }
        boolean empty = items.isEmpty();
        emptyMenuLabel.setVisible(empty);
        emptyMenuLabel.setManaged(empty);
        relayout();
    }

    private void showAllergies() {
        Set<String> allergies = state.getAllergies();
        allergySummary.setText(allergies.isEmpty() ? "" : "Avoiding: " + String.join(", ", allergies));
    }

    // ---- responsive sizing ----------------------------------------------------------

    /** Sizes hero/picks and the dish grid from the space the menu column actually has. */
    private void relayout() {
        Insets pad = menuContent.getInsets();
        double width = menuContent.getWidth() - pad.getLeft() - pad.getRight();
        if (width <= 0) {
            return;
        }
        double gap = heroRow.getHgap();
        boolean sideBySide = width >= SIDE_BY_SIDE_MIN;
        double heroWidth = sideBySide ? Math.floor((width - gap) * 0.512) : width;
        double picksWidth = sideBySide ? Math.floor(width - gap - heroWidth) : width;
        heroCard.setPrefWidth(heroWidth);
        heroCard.setMaxWidth(heroWidth);
        picksBox.setPrefWidth(picksWidth);
        picksBox.setMaxWidth(picksWidth);
        picksBox.setMinHeight(sideBySide ? heroCard.getHeight() : Region.USE_COMPUTED_SIZE);
        heroRow.setPrefWrapLength(width);

        double cardGap = menuList.getHgap();
        int columns = Math.max(1, (int) ((width + cardGap) / (DISH_MIN_WIDTH + cardGap)));
        double cardWidth = Math.floor((width - cardGap * (columns - 1)) / columns);
        for (Node node : menuList.getChildren()) {
            if (node instanceof Region card) {
                card.setPrefWidth(cardWidth);
                card.setMaxWidth(cardWidth);
            }
        }
        menuList.setPrefWrapLength(width);
    }

    private String greeting(LocalTime now) {
        String part = now.getHour() < 12 ? "Good morning" : now.getHour() < 17 ? "Good afternoon" : "Good evening";
        return part + " 👋 · " + state.whereLabel();
    }
}
