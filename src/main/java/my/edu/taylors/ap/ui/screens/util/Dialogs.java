// AI-ASSISTED: Claude, 2026-12-15
// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.net.URL;
import java.util.Optional;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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

    /** Asks for one line of text; empty when the customer pressed Cancel. Nothing typed here is logged. */
    public static Optional<String> askText(String title, String message, String prompt) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("LYS Kopi AI");
        dialog.setHeaderText(null);

        Label icon = new Label("\uD83D\uDCF1");              // phone emoji
        icon.getStyleClass().add("kp-dialog-icon");
        Label heading = new Label(title);
        heading.getStyleClass().add("kp-dialog-title");
        Label text = new Label(message);
        text.getStyleClass().add("kp-dialog-text");
        text.setWrapText(true);
        text.setMaxWidth(340);
        TextField field = new TextField();
        field.setPromptText(prompt);
        field.getStyleClass().add("kp-dialog-field");

        VBox box = new VBox(10, heading, text, field);
        HBox row = new HBox(16, icon, box);
        row.setAlignment(Pos.TOP_LEFT);
        row.setPadding(new Insets(6, 4, 4, 4));

        ButtonType ok = new ButtonType("Continue", ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.setContent(row);
        pane.getButtonTypes().setAll(ok, ButtonType.CANCEL);
        pane.setMinHeight(Region.USE_PREF_SIZE);
        style(pane);

        dialog.setResultConverter(button -> button == ok ? field.getText() : null);
        Window owner = activeWindow();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        Platform.runLater(field::requestFocus);
        return dialog.showAndWait();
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
