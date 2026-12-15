// AI-ASSISTED: Claude, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.Instant;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.StaffAuth;

/** Figma frame 14 – staff PIN login (validated; locks for 30 s after 5 wrong PINs). */
public class StaffLoginController {

    /** One checker for the whole app run, so the lockout survives leaving the screen. */
    private static final StaffAuth AUTH = new StaffAuth();

    @FXML private VBox staffLoginRoot;
    @FXML private VBox brandPanel;
    @FXML private BrandPanelController brandPanelController;
    @FXML private Button backButton;
    @FXML private VBox loginCard;
    @FXML private PasswordField pinField;
    @FXML private Label pinDots;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;

    @FXML
    private void initialize() {
        brandPanelController.bindWidthTo(staffLoginRoot);
        // the dots show only while the box is empty, so the cursor stays in the middle of the box
        pinDots.visibleProperty().bind(pinField.textProperty().isEmpty());
        // Only digits, at most 8 (like the 8 dots in Figma).
        pinField.textProperty().addListener((obs, oldText, newText) -> {
            if (newText != null && !newText.matches("\\d{0," + StaffAuth.MAX_DIGITS + "}")) {
                pinField.setText(oldText);
            }
        });
    }

    @FXML
    private void onBack(ActionEvent event) {
        if (!SceneNavigator.get().goBack()) {
            SceneNavigator.get().home();
        }
    }

    @FXML
    private void onLogin(ActionEvent event) {
        Instant now = Instant.now();
        StaffAuth.Result result = AUTH.check(pinField.getText(), now);
        switch (result) {
            case OK -> {
                AppState.get().setStaffLoggedIn(true);
                pinField.clear();
                SceneNavigator.get().replace(Route.STAFF_TABLES);
            }
            case INVALID_FORMAT -> showError("Please enter the " + StaffAuth.MIN_DIGITS + "–"
                    + StaffAuth.MAX_DIGITS + " digit staff PIN.");
            case WRONG_PIN -> {
                pinField.clear();
                showError("Wrong PIN. " + AUTH.attemptsLeft() + " tries left.");
            }
            case LOCKED -> {
                pinField.clear();
                showError("Too many wrong PINs. Try again in " + Math.max(1, AUTH.secondsLocked(now)) + " seconds.");
            }
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        pinField.requestFocus();
    }
}
