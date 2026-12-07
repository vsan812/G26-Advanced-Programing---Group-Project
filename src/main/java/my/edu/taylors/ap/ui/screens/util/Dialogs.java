// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.net.URL;
import java.util.Optional;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.stage.Window;
import my.edu.taylors.ap.ui.screens.ScreensApp;

/** Friendly alerts styled with base.css. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void info(String title, String message) {
        Alert alert = build(Alert.AlertType.INFORMATION, title, message);
        alert.showAndWait();
    }

    public static void warn(String title, String message) {
        Alert alert = build(Alert.AlertType.WARNING, title, message);
        alert.showAndWait();
    }

    /** Shows an error; technical detail goes to stderr, not to the customer. */
    public static void error(String title, String message, Throwable cause) {
        if (cause != null) {
            System.err.println(title + ": " + message);
            cause.printStackTrace();
        }
        Alert alert = build(Alert.AlertType.ERROR, title, message);
        alert.showAndWait();
    }

    /** Asks a question with custom buttons; returns the button pressed. */
    public static Optional<ButtonType> ask(String title, String message, ButtonType... buttons) {
        Alert alert = build(Alert.AlertType.CONFIRMATION, title, message);
        alert.getButtonTypes().setAll(buttons);
        return alert.showAndWait();
    }

    /** Adds base.css to any dialog pane so dialogs match the app. */
    public static void style(DialogPane pane) {
        URL css = ScreensApp.class.getResource("css/base.css");
        if (css != null) {
            pane.getStylesheets().add(css.toExternalForm());
        }
        pane.getStyleClass().add("kp-dialog");
    }

    private static Alert build(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        style(alert.getDialogPane());
        Window owner = activeWindow();
        if (owner != null) {
            alert.initOwner(owner);
        }
        return alert;
    }

    private static Window activeWindow() {
        for (Window w : Window.getWindows()) {
            if (w.isFocused()) {
                return w;
            }
        }
        return Window.getWindows().isEmpty() ? null : Window.getWindows().get(0);
    }
}
