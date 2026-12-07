// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.time.LocalTime;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.model.SampleMenu;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/** Left brand panel: pour logo, features, "Today's favourites", opening hours. */
public class BrandPanelController {

    /** Opening hours shown in the footer. */
    private static final LocalTime OPENS = LocalTime.of(7, 0);
    private static final LocalTime CLOSES = LocalTime.of(22, 0);

    @FXML private VBox brandPanel;
    @FXML private ScrollPane brandScroll;
    @FXML private VBox brandContent;
    @FXML private HBox logoHolder;
    @FXML private HBox favouritesRow;
    @FXML private Label hoursLabel;
    @FXML private Region openDot;
    @FXML private Label openStatusLabel;

    private final AppState state = AppState.get();

    @FXML
    private void initialize() {
        Node logo = Images.viewOrText("logo-pour-lee-yi-san.png", 432, 252,
                "Lee Yi San\nKOPITIAM", "pour-logo-fallback");
        if (logo instanceof ImageView view) {
            // Logo scales with the panel: never wider than the panel, never taller
            // than ~30 % of it, and never above its exported size.
            view.fitWidthProperty().bind(Responsive.fractionClamped(
                    brandPanel.widthProperty(), 0.80, 200, 432));
            view.fitHeightProperty().bind(Responsive.fractionClamped(
                    brandPanel.heightProperty(), 0.27, 90, 252));
        }
        logoHolder.getChildren().add(logo);

        buildFavourites();
        updateOpenStatus(LocalTime.now());
    }

    /**
     * Frame 1 variant: big mug mascot + "Lee Yi San Kopitiam" script title (both PNGs)
     * instead of the pour logo used on the seating screen.
     */
    public void useLandingArt() {
        Node mascot = Images.viewOrText("mascot-large.png", 200, 200, "☕", "mascot-fallback");
        if (mascot instanceof ImageView view) {
            view.fitHeightProperty().bind(Responsive.fractionClamped(
                    brandPanel.heightProperty(), 0.20, 96, 200));
            view.fitWidthProperty().bind(view.fitHeightProperty());
        }
        Node title = Images.viewOrText("script-title.png", 277, 141,
                "Lee Yi San\nKopitiam", "script-title-fallback");
        if (title instanceof ImageView view) {
            view.fitWidthProperty().bind(Responsive.fractionClamped(
                    brandPanel.widthProperty(), 0.62, 180, 300));
        }
        VBox art = new VBox(mascot, title);
        art.getStyleClass().add("landing-art");
        art.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(art, Priority.ALWAYS);
        logoHolder.getChildren().setAll(art);
        logoHolder.getStyleClass().add("landing-art-holder");
    }

    /** Makes the panel ~32 % of {@code container}'s width, clamped to 320-480 px. */
    public void bindWidthTo(Region container) {
        brandPanel.prefWidthProperty().bind(
                Responsive.fractionClamped(container.widthProperty(), 0.32, 320, 480));
        brandPanel.setMinWidth(300);
        brandPanel.setMaxWidth(500);
    }

    private void buildFavourites() {
        favouritesRow.getChildren().clear();
        // Today's most ordered items (counts only, nothing about customers); popular items if nobody ordered yet.
        for (MenuItem item : state.todaysFavourites(4)) {
            favouritesRow.getChildren().add(favouriteTile(item));
        }
    }

    private VBox favouriteTile(MenuItem item) {
        Node pic = Images.viewOrText(item.imageFile(), 52, 44, item.fallbackIcon(), "ssf-pic-fallback");
        HBox picBox = new HBox(pic);
        picBox.getStyleClass().add("ssf-pic");

        Label name = new Label(item.name());
        name.getStyleClass().add("ssf-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);

        Label price = new Label(Money.format(item.priceSen()));
        price.getStyleClass().add("ssf-price");

        VBox tile = new VBox(picBox, name, price);
        tile.getStyleClass().add("ss-food");
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        return tile;
    }

    private void updateOpenStatus(LocalTime now) {
        boolean open = !now.isBefore(OPENS) && now.isBefore(CLOSES);
        openStatusLabel.setText(open ? "Open now" : "Closed now");
        openStatusLabel.getStyleClass().removeAll("ss-open", "ss-closed");
        openStatusLabel.getStyleClass().add(open ? "ss-open" : "ss-closed");
        openDot.getStyleClass().removeAll("open-dot", "closed-dot");
        openDot.getStyleClass().add(open ? "open-dot" : "closed-dot");
    }
}
