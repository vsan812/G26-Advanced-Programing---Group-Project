// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.state.AppState.Language;
import my.edu.taylors.ap.ui.screens.util.Images;

/** Header bar: logo, EN/BM switch and a live clock. */
public class TopBarController {

    private static final DateTimeFormatter CLOCK_FORMAT =
            DateTimeFormatter.ofPattern("EEE, h:mma", Locale.ENGLISH);

    @FXML private HBox topBar;
    @FXML private HBox brandMarkHolder;
    @FXML private Label brandTitle;
    @FXML private Label brandTagline;
    @FXML private ToggleButton langEnButton;
    @FXML private ToggleButton langBmButton;
    @FXML private Label clockLabel;
    @FXML private Button backToMenuButton;
    @FXML private Button logoutButton;
    @FXML private Button customerLogoutButton;

    private final AppState state = AppState.get();
    private final ToggleGroup languageGroup = new ToggleGroup();
    private Timeline clock;

    @FXML
    private void initialize() {
        brandMarkHolder.getChildren().add(
                Images.viewOrText("logo-brand-mark.png", 46, 55, "☕", "brand-mark-fallback"));
        Tooltip.install(brandMarkHolder, new Tooltip("Back to the start page"));

        langEnButton.setToggleGroup(languageGroup);
        langBmButton.setToggleGroup(languageGroup);
        showLanguage();
        state.addLanguageListener(this::showLanguage);

        updateClock();
        clock = new Timeline(new KeyFrame(Duration.seconds(20), e -> updateClock()));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
        // Stop the timer when this header leaves the window (screen change).
        topBar.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                clock.stop();
            } else {
                if (clock.getStatus() != Animation.Status.RUNNING) {
                    clock.play();
                }
                updateCustomerLogout();
            }
        });
    }

    /** Shows the "← Back to menu" pill (receipt screen, Figma frame 11). */
    public void showBackToMenu(boolean show) {
        backToMenuButton.setVisible(show);
        backToMenuButton.setManaged(show);
    }

    /** Shows the "Log out" pill (staff screens, Figma frames 15–20). */
    public void showLogout(boolean show) {
        logoutButton.setVisible(show);
        logoutButton.setManaged(show);
    }

    /** The customer "Log out" pill appears on the seating, menu and order screens only. */
    private void updateCustomerLogout() {
        Route current = SceneNavigator.get().getCurrent();
        boolean show = current == Route.SEATING || current == Route.MAIN_PAGE || current == Route.ORDER_PAGE;
        customerLogoutButton.setVisible(show);
        customerLogoutButton.setManaged(show);
    }

    /** Back to the start page. The table and any sent orders are kept, so the customer returns to the same table. */
    @FXML
    private void onCustomerLogout(ActionEvent event) {
        state.customerLogout();
        SceneNavigator.get().home();
    }

    @FXML
    private void onLogout(ActionEvent event) {
        state.setStaffLoggedIn(false);
        SceneNavigator.get().home();
    }

    @FXML
    private void onBackToMenu(ActionEvent event) {
        SceneNavigator.get().replace(Route.MAIN_PAGE);
    }

    /** Logo or title click: back to the landing page (keeps the current order). */
    @FXML
    private void onLogoClicked(MouseEvent event) {
        SceneNavigator navigator = SceneNavigator.get();
        if (navigator.getCurrent() != Route.LANDING) {
            navigator.home();
        }
    }

    @FXML
    private void onLanguageEn(ActionEvent event) {
        state.setLanguage(Language.EN);
        showLanguage();
    }

    @FXML
    private void onLanguageBm(ActionEvent event) {
        state.setLanguage(Language.BM);
        showLanguage();
    }

    /** Keeps exactly one pill selected (a toggle group alone allows none). */
    private void showLanguage() {
        boolean bm = state.getLanguage() == Language.BM;
        langEnButton.setSelected(!bm);
        langBmButton.setSelected(bm);
        brandTagline.setText(bm ? "Pesan awal, tanya apa sahaja" : "Order ahead, ask anything");
    }

    private void updateClock() {
        String text = LocalDateTime.now().format(CLOCK_FORMAT)
                .replace("AM", "am").replace("PM", "pm");
        clockLabel.setText(text);
    }
}
