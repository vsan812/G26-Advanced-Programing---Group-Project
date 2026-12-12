// AI-ASSISTED: Claude, 2026-12-12
package my.edu.taylors.ap.ui.screens.util;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import my.edu.taylors.ap.trace.TraceLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The "Agent trace" and "Data" tabs of the original app, as a small window for the new customer screens.
 * It only READS: trace lines come from the existing {@link TraceLogger#addObserver} hook (the trace file is
 * written by the logger exactly as before) and the Data tab reads the scenario's JSON files.
 * RealScreensApp calls {@link #install} once; the chat header button calls {@link #show}.
 */
public final class TraceWindow {

    static final String QUILLMARK = "generated";

    private static final int MAX_LINES = 300;
    private static final ObservableList<String> LINES = FXCollections.observableArrayList();

    private static List<Path> dataFiles = List.of();
    private static boolean installed;
    private static TraceLogger tracer;
    private static Stage stage;
    private static Runnable refreshData = () -> { };

    private TraceWindow() {
    }

    /** Starts collecting trace lines (so the window shows everything since the app started). */
    public static synchronized void install(TraceLogger trace, List<Path> files) {
        dataFiles = files == null ? List.of() : List.copyOf(files);
        tracer = trace;
        if (installed) {
            return;
        }
        installed = true;
        trace.addObserver(line -> Platform.runLater(() -> {
            LINES.add(line);
            if (LINES.size() > MAX_LINES) {
                LINES.remove(0, LINES.size() - MAX_LINES);
            }
            refreshData.run();      // a tool call may just have changed orders.json
        }));
    }

    /**
     * Records something the APP did without asking the AI (a cart order, an order sent to the kitchen),
     * so the trace shows every step of the demo. Same TraceLogger and hash chain as the agent's lines.
     * Pass key/value pairs, e.g. note("app.order.placed", "orderId", "KO-0021").
     */
    public static void note(String type, String... keyValues) {
        TraceLogger t = tracer;
        if (t == null) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            data.put(keyValues[i], keyValues[i + 1]);
        }
        try {
            t.log(type, data);
        } catch (RuntimeException e) {
            // tracing must never stop a customer's order
        }
    }

    /** Opens the window (or brings it to the front if it is already open). */
    public static void show(Window owner) {
        if (stage == null) {
            stage = build(owner);
        }
        stage.show();
        stage.toFront();
        refreshData.run();
    }

    private static Stage build(Window owner) {
        ListView<String> trace = new ListView<>(LINES);
        trace.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");
        LINES.addListener((ListChangeListener<String>) c -> {
            if (!LINES.isEmpty()) {
                trace.scrollTo(LINES.size() - 1);
            }
        });

        ComboBox<Path> files = new ComboBox<>(FXCollections.observableArrayList(dataFiles));
        TextArea fileView = new TextArea();
        fileView.setEditable(false);
        fileView.setStyle("-fx-font-family: monospace; -fx-font-size: 11px;");
        Runnable refresh = () -> {
            if (stage != null && stage.isShowing() && files.getValue() != null) {
                fileView.setText(readQuietly(files.getValue()));
            }
        };
        files.setOnAction(e -> refresh.run());
        Button reload = new Button("Refresh");
        reload.setOnAction(e -> refresh.run());
        if (!dataFiles.isEmpty()) {
            files.setValue(dataFiles.get(0));
        }
        refreshData = refresh;

        VBox dataPane = new VBox(6, new HBox(6, files, reload), fileView);
        dataPane.setPadding(new Insets(6));
        VBox.setVgrow(fileView, Priority.ALWAYS);

        TabPane tabs = new TabPane(new Tab("Agent trace", trace), new Tab("Data", dataPane));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Stage s = new Stage();
        if (owner != null) {
            s.initOwner(owner);
        }
        s.setTitle("LYS Kopi AI - Agent trace and data");
        s.setScene(new Scene(tabs, 680, 760));
        return s;
    }

    private static String readQuietly(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            return "(cannot read " + p + ": " + e.getMessage() + ")";
        }
    }
}
