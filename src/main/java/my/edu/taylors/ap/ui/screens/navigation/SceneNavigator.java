// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.navigation;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.Deque;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import my.edu.taylors.ap.ui.screens.ScreensApp;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Dialogs;

/**
 * Owns the single shared {@link Scene}. Screens are swapped inside it, so the
 * window size, the stylesheet and the optional overlay (watermark) persist.
 *
 * <pre>
 * appRoot (StackPane)
 *  ├─ screenScroll (ScrollPane) – current screen; scrolls only when the window
 *  │                              is smaller than the screen's minimum size
 *  └─ overlayLayer (StackPane)  – mouse-transparent, holds the watermark
 * </pre>
 */
public final class SceneNavigator {

    private static final String BASE_CSS = "css/base.css";

    private static SceneNavigator instance;

    private final Stage stage;
    private final Scene scene;
    private final StackPane appRoot = new StackPane();
    private final ScrollPane screenScroll = new ScrollPane();
    private final StackPane overlayLayer = new StackPane();
    private final Deque<Route> backStack = new ArrayDeque<>();
    private Route current;

    private SceneNavigator(Stage stage, double width, double height) {
        this.stage = stage;

        screenScroll.setFitToWidth(true);
        screenScroll.setFitToHeight(true);
        screenScroll.getStyleClass().add("app-scroll");

        overlayLayer.setMouseTransparent(true);
        overlayLayer.setPickOnBounds(false);
        overlayLayer.getStyleClass().add("overlay-layer");

        appRoot.getStyleClass().add("app-root");
        appRoot.getChildren().addAll(screenScroll, overlayLayer);

        scene = new Scene(appRoot, width, height);
        URL css = ScreensApp.class.getResource(BASE_CSS);
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        } else {
            Dialogs.error("Missing stylesheet", "Could not find " + BASE_CSS + ". The app will run unstyled.", null);
        }
        stage.setScene(scene);
    }

    /** Creates the navigator for this stage. Call once from {@code Application.start}. */
    public static SceneNavigator init(Stage stage, double width, double height) {
        instance = new SceneNavigator(stage, width, height);
        return instance;
    }

    public static SceneNavigator get() {
        if (instance == null) {
            throw new IllegalStateException("SceneNavigator.init(stage, w, h) has not been called");
        }
        return instance;
    }

    public Scene getScene() {
        return scene;
    }

    public Stage getStage() {
        return stage;
    }

    public Route getCurrent() {
        return current;
    }

    public boolean canGoBack() {
        return !backStack.isEmpty();
    }

    /** Shows {@code route} and remembers the current screen for {@link #goBack()}. */
    public void goTo(Route requested) {
        Route route = guard(requested);
        Parent screen = load(route);
        if (screen == null) {
            return;
        }
        if (current != null) {
            backStack.push(current);
        }
        show(route, screen);
    }

    /** Shows {@code route} without adding the current screen to the back stack. */
    public void replace(Route requested) {
        Route route = guard(requested);
        Parent screen = load(route);
        if (screen != null) {
            show(route, screen);
        }
    }

    /** Returns to the previous screen; {@code false} when there is nothing to go back to. */
    public boolean goBack() {
        if (backStack.isEmpty()) {
            return false;
        }
        Route previous = backStack.peek();
        Parent screen = load(previous);
        if (screen == null) {
            return false;
        }
        backStack.pop();
        show(previous, screen);
        return true;
    }

    /** Back to the landing page (header logo); forgets the back stack. */
    public void home() {
        Parent screen = load(Route.LANDING);
        if (screen != null) {
            backStack.clear();
            show(Route.LANDING, screen);
        }
    }

    /**
     * Stacks a node above every screen, e.g. the skeleton's
     * {@code Watermark.overlay(profile)}. The node is added once to the
     * persistent overlay layer and stays there across screen changes.
     * Pass {@code null} to remove it.
     */
    public void setOverlay(Node overlay) {
        if (overlay == null) {
            overlayLayer.getChildren().clear();
        } else {
            overlayLayer.getChildren().setAll(overlay);
        }
    }

    /** Staff screens without a staff login go to the login screen instead. */
    private static Route guard(Route route) {
        return route.staffOnly() && !AppState.get().isStaffLoggedIn() ? Route.STAFF_LOGIN : route;
    }

    private Parent load(Route route) {
        URL fxml = ScreensApp.class.getResource(route.fxmlPath());
        if (fxml == null) {
            Dialogs.error("Screen not found", "Could not find " + route.fxmlPath() + ".", null);
            return null;
        }
        // Listeners registered by the old screen's controllers are dropped first,
        // so the controllers of the new screen are the only ones notified.
        AppState.get().clearScreenListeners();
        try {
            FXMLLoader loader = new FXMLLoader(fxml);
            return loader.load();
        } catch (IOException | RuntimeException e) {
            Dialogs.error("Could not open screen", "Loading " + route.fxmlPath() + " failed.", e);
            return null;
        }
    }

    private void show(Route route, Parent screen) {
        current = route;
        screenScroll.setContent(screen);
        screenScroll.setVvalue(0);
        screenScroll.setHvalue(0);
        stage.setTitle(route.title());
    }
}
