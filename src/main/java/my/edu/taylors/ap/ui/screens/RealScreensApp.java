// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-12
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.stage.Screen;
import javafx.stage.Stage;
import my.edu.taylors.ap.AgentRuntime;
import my.edu.taylors.ap.config.AppConfig;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.mine.MyKopitiamRules;
import my.edu.taylors.ap.scenario.mine.MyKopitiamService;
import my.edu.taylors.ap.ui.Watermark;
import my.edu.taylors.ap.ui.screens.util.Pricing;
import my.edu.taylors.ap.ui.screens.model.RealMenu;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.util.Fonts;
import my.edu.taylors.ap.ui.screens.util.Responsive;
import my.edu.taylors.ap.ui.screens.util.InputScreening;
import my.edu.taylors.ap.ui.screens.util.TraceWindow;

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
            java.nio.file.Path menuJson = cfg.scenariosDir().resolve(runtime.profile().scenario().folder())
                    .resolve("data").resolve("menu.json");
            AppState.get().replaceMenu(RealMenu.load(menuJson));
            // Real prices: the same MyKopitiamService the agent uses (house rules K1-K4, seeded values).
            MyKopitiamRules rules = MyKopitiamRules.from(runtime.profile());
            MyKopitiamService priceService = new MyKopitiamService(
                    JsonStore.of(menuJson, my.edu.taylors.ap.scenario.mine.MenuItem.class).findAll(),
                    rules, cfg.clock());
            Pricing.install(priceService, rules.serviceChargePercent());
            Pricing.installTreat(rules.freeToastThresholdSen(), () -> java.time.LocalDateTime.now(cfg.clock()));
            Pricing.installHouseRules(rules);
            // House rule K2 (Teh Tarik cap per order in the weekday rush) is a limit per order, not stock.
            AppState.get().installRushHourCap(rules.rushHourTehTarikCap(), rules.rushHourEndMinute(),
                    () -> java.time.LocalDateTime.now(cfg.clock()));
            // Real floor plan from runtime/floor-plan.json (created with a default the first time).
            try {
                AppState.get().installFloorPlan(my.edu.taylors.ap.ui.screens.util.FloorPlanFile
                        .loadOrCreate(cfg.runtimeDir().resolve("floor-plan.json")));
            } catch (Exception planError) {
                new Alert(Alert.AlertType.WARNING, "Could not read runtime/floor-plan.json, so the default "
                        + "tables are used. " + planError.getMessage()).showAndWait();
            }
            AppState.get().installAi((customerId, message) -> runtime.assistant().chat(customerId, message));
            AppState.get().installStructured((customerId, text) -> runtime.module().runStructured(customerId, text));
            AppState.get().installTrace(runtime.trace());   // NEW
            // Real chat: customer messages go to the same agent as the original app (Ollama + tools + guardrails).
            AppState.get().installAi((customerId, message) -> runtime.assistant().chat(customerId, message));
            // Real structured-output order extraction (B3): same runtime, the module's extractor + house rules.
            AppState.get().installStructured((customerId, text) -> runtime.module().runStructured(customerId, text));
            // Agent trace + Data window opened by the "Trace" button in the chat header (same trace as the original app).
            TraceWindow.install(runtime.trace(), runtime.module().dataFiles());
            // Orders the app handles itself are checked by the same input guardrails first.
            InputScreening.install(runtime.module().inputGuardrails());
            // Real orders, queue, busy tables and "today's favourites" from runtime/orders.json.
            for (Object tool : runtime.module().tools()) {
                if (tool instanceof my.edu.taylors.ap.scenario.mine.MyKopitiamTools realTools) {
                    AppState.get().installGateway(new my.edu.taylors.ap.ui.screens.state.RealOrderGateway(
                            realTools,
                            JsonStore.of(cfg.runtimeDir().resolve("orders.json"),
                                    my.edu.taylors.ap.scenario.mine.OrderRecord.class),
                            JsonStore.of(cfg.runtimeDir().resolve("quotes.json"),
                                    my.edu.taylors.ap.scenario.mine.StoredQuote.class),
                            cfg.clock()));
                }
            }
            // Seated parties survive a restart until staff press "Clear table" (runtime/table-sessions.json).
            // Loaded after the floor plan and the real orders, so their tables show busy with their orders.
            AppState.get().installTableSessionsFile(new my.edu.taylors.ap.ui.screens.state.TableSessionsFile(
                    cfg.runtimeDir().resolve("table-sessions.json")));
        } catch (Exception e) {
            Alert a = new Alert(Alert.AlertType.WARNING,
                    "Could not load menu.json / house rules, so sample data is shown. " + e.getMessage());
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
        try {
            AppState.get().parkForShutdown();   // the seated table waits until its customer types the same phone again
        } catch (RuntimeException e) {
            System.err.println("Could not save the seated tables: " + e.getMessage());
        }
        if (runtime != null) {
            runtime.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
