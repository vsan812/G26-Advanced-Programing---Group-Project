// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens;

import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.util.Fonts;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/**
 * JavaFX application for the Kopitiam customer screens.
 */
public class ScreensApp extends Application {

    /** Figma frame size. */
    public static final double DESIGN_WIDTH = 1440;
    public static final double DESIGN_HEIGHT = 1024;
    /** Smallest window we still lay out without scrolling (approx. 1366x768 at 125-150 % scaling). */
    public static final double MIN_WIDTH = 900;
    public static final double MIN_HEIGHT = 560;

    @Override
    public void start(Stage stage) {
        Fonts.loadAll();

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        boolean fitsDesign = screen.getWidth() >= DESIGN_WIDTH && screen.getHeight() >= DESIGN_HEIGHT;
        double width = fitsDesign ? DESIGN_WIDTH : screen.getWidth();
        double height = fitsDesign ? DESIGN_HEIGHT : screen.getHeight();

        SceneNavigator navigator = SceneNavigator.init(stage, width, height);
        Responsive.install(navigator.getScene());

        // Group project: stack the skeleton's watermark on every screen, e.g.
        // navigator.setOverlay(Watermark.overlay(profile));

        navigator.goTo(Route.LANDING);

        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        if (!fitsDesign) {
            stage.setMaximized(true);
        }
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
