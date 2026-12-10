// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import javafx.scene.text.Font;
import my.edu.taylors.ap.ui.screens.ScreensApp;

/**
 * Registers the design fonts from {@code fonts/} if they are present. Missing
 * files are skipped and JavaFX falls back to the system font.
 */
public final class Fonts {

    /** Files looked for in {@code fonts/}. Families used in CSS are noted. */
    public static final List<String> FILES = List.of(
            "Fredoka-Regular.ttf",       // "Fredoka" – main text
            "Fredoka-Bold.ttf",          // "Fredoka" bold
            "Pacifico-Regular.ttf",      // "Pacifico" – script words ("today?", "Lee Yi San")
            "Poppins-Regular.ttf",       // "Poppins"
            "Poppins-Bold.ttf",          // "Poppins" bold
            "Calistoga-Regular.ttf",     // "Calistoga"  – header title, KOPITIAM
            "GreatVibes-Regular.ttf",    // "Great Vibes" – script words ("today?", "Lee Yi San")
            "InriaSerif-Regular.ttf",    // "Inria Serif" – header clock
            "Poppins-SemiBold.ttf",      // optional extra weights (names from the first preview)
            "Poppins-ExtraBold.ttf",
            "Merriweather-Regular.ttf",  // optional, brief's alternative serif
            "Merriweather-Bold.ttf",
            "DancingScript-Regular.ttf", // optional, brief's alternative script
            "DancingScript-Bold.ttf"
    );

    private Fonts() {
    }

    public static void loadAll() {
        for (String file : FILES) {
            try (InputStream in = ScreensApp.class.getResourceAsStream("fonts/" + file)) {
                if (in == null) {
                    continue;
                }
                Font font = Font.loadFont(in, 12);
                if (font == null) {
                    System.err.println("Font file could not be read: " + file);
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("Skipping font " + file + ": " + e.getMessage());
            }
        }
    }
}
