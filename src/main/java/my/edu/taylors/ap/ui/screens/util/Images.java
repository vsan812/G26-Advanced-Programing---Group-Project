// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.net.URL;
import java.util.Optional;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import my.edu.taylors.ap.ui.screens.ScreensApp;

/**
 * Loads PNGs from {@code images/}. When a file is missing or broken it returns a
 * text fallback instead, so the app still runs.
 */
public final class Images {

    private Images() {
    }

    public static Optional<Image> load(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return Optional.empty();
        }
        try {
            URL url = ScreensApp.class.getResource("images/" + fileName);
            if (url == null) {
                return Optional.empty();
            }
            Image image = new Image(url.toExternalForm());
            return image.isError() ? Optional.empty() : Optional.of(image);
        } catch (RuntimeException e) {
            System.err.println("Could not load image " + fileName + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * An {@link ImageView} sized to fit {@code fitWidth x fitHeight} (aspect ratio kept),
     * or a {@link Label} showing {@code fallbackText} with {@code fallbackStyleClass}.
     */
    public static Node viewOrText(String fileName, double fitWidth, double fitHeight,
                                  String fallbackText, String fallbackStyleClass) {
        Optional<Image> image = load(fileName);
        if (image.isPresent()) {
            ImageView view = new ImageView(image.get());
            view.setPreserveRatio(true);
            view.setSmooth(true);
            if (fitWidth > 0) {
                view.setFitWidth(fitWidth);
            }
            if (fitHeight > 0) {
                view.setFitHeight(fitHeight);
            }
            return view;
        }
        Label fallback = new Label(fallbackText);
        fallback.getStyleClass().add(fallbackStyleClass);
        fallback.setWrapText(true);
        return fallback;
    }
}
