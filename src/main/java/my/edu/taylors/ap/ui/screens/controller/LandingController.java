// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/** Figma frame 1 – landing page: "I'm a customer" or "Staff / Admin". */
public class LandingController {

    @FXML private VBox landingRoot;
    @FXML private VBox brandPanel;
    @FXML private BrandPanelController brandPanelController;
    @FXML private ScrollPane welcomeScroll;
    @FXML private VBox welcomeArea;
    @FXML private HBox welcomeLogoHolder;
    @FXML private HBox roleCards;
    @FXML private VBox customerCard;
    @FXML private VBox staffCard;
    @FXML private Button startOrderingButton;
    @FXML private Button staffLoginButton;

    @FXML
    private void initialize() {
        brandPanelController.bindWidthTo(landingRoot);
        brandPanelController.useLandingArt();

        Node logo = Images.viewOrText("welcome-logo.png", 770, 448,
                "Welcome to\nLee Yi San KOPITIAM\nYours everyday tastes of happiness", "welcome-logo-fallback");
        if (logo instanceof ImageView view) {
            // Scales with the free space: up to the exported 770 x 448, never pushing the cards off.
            view.fitWidthProperty().bind(Responsive.fractionClamped(
                    welcomeArea.widthProperty(), 0.84, 320, 770));
            view.fitHeightProperty().bind(Responsive.fractionClamped(
                    welcomeArea.heightProperty(), 0.46, 170, 448));
        }
        welcomeLogoHolder.getChildren().add(logo);
    }

    @FXML
    private void onStartOrdering(ActionEvent event) {
        openCustomerFlow();
    }

    @FXML
    private void onCustomerCardClicked(MouseEvent event) {
        openCustomerFlow();
    }

    @FXML
    private void onStaffLogin(ActionEvent event) {
        openStaffFlow();
    }

    @FXML
    private void onStaffCardClicked(MouseEvent event) {
        openStaffFlow();
    }

    private void openCustomerFlow() {
        SceneNavigator.get().goTo(Route.SEATING);
    }

    private void openStaffFlow() {
        // Already logged in → straight to the dashboard; otherwise the PIN screen (frame 14).
        SceneNavigator.get().goTo(AppState.get().isStaffLoggedIn() ? Route.STAFF_TABLES : Route.STAFF_LOGIN);
    }
}
