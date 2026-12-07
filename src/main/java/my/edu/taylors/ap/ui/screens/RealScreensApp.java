// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.stage.Screen;
import javafx.stage.Stage;
import my.edu.taylors.ap.AgentRuntime;
import my.edu.taylors.ap.config.AppConfig;
import my.edu.taylors.ap.ui.Watermark;
import my.edu.taylors.ap.ui.screens.model.RealMenu;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.util.Fonts;
import my.edu.taylors.ap.ui.screens.util.Responsive;

/** Real entry point: Figma screens + the real agent runtime + the required watermark. */
public class RealScreensApp extends Application {

    static final String QUILLMARK = "generated";

    private AgentRuntime runtime;

    @Override
    public void start(Stage stage) {
        try {
            AppConfig config = AppConfig.load();
            runtime = AgentRuntime.start(config, config.clock());
        } catch (Exception e) {
            Alert a = new Alert(Alert.AlertType.ERROR, e.getClass().getSimpleName() + ": " + e.getMessage());
            a.setHeaderText("The agent could not start");
            a.showAndWait();
            Platform.exit();
            return;
        }
        try {
            // Real menu: scenarios/<scenario>/data/menu.json (read-only). Edit it, restart, and the UI follows.
            AppConfig cfg = runtime.config();
            AppState.get().replaceMenu(RealMenu.load(
                    cfg.scenariosDir().resolve(runtime.profile().scenario().folder())
                            .resolve("data").resolve("menu.json")));
        } catch (Exception e) {
            Alert a = new Alert(Alert.AlertType.WARNING,
                    "Could not read menu.json, so the sample menu is shown. " + e.getMessage());
            a.showAndWait();
        }
        Fonts.loadAll();
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        boolean fits = screen.getWidth() >= ScreensApp.DESIGN_WIDTH && screen.getHeight() >= ScreensApp.DESIGN_HEIGHT;
        double w = fits ? ScreensApp.DESIGN_WIDTH : screen.getWidth();
        double h = fits ? ScreensApp.DESIGN_HEIGHT : screen.getHeight();

        SceneNavigator navigator = SceneNavigator.init(stage, w, h);
        Responsive.install(navigator.getScene());
        navigator.setOverlay(Watermark.overlay(runtime.profile()));   // required watermark
        navigator.goTo(Route.LANDING);

        stage.setMinWidth(ScreensApp.MIN_WIDTH);
        stage.setMinHeight(ScreensApp.MIN_HEIGHT);
        if (!fits) {
            stage.setMaximized(true);
        }
        stage.show();
    }

    @Override
    public void stop() throws Exception {
        if (runtime != null) {
            runtime.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
