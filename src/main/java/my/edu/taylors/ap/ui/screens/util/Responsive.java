// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.beans.value.ObservableDoubleValue;
import javafx.scene.Parent;
import javafx.scene.Scene;

/**
 * Adds size classes to the scene root so CSS can tighten the layout:
 * <ul>
 *   <li>{@code .compact} when the height is below {@value #COMPACT_HEIGHT}px</li>
 *   <li>{@code .narrow} when the width is below {@value #NARROW_WIDTH}px</li>
 * </ul>
 */
public final class Responsive {

    public static final double COMPACT_HEIGHT = 820;
    public static final double NARROW_WIDTH = 1280;

    private Responsive() {
    }

    public static void install(Scene scene) {
        Runnable update = () -> apply(scene);
        scene.widthProperty().addListener((obs, o, n) -> update.run());
        scene.heightProperty().addListener((obs, o, n) -> update.run());
        scene.rootProperty().addListener((obs, o, n) -> update.run());
        update.run();
    }

    private static void apply(Scene scene) {
        Parent root = scene.getRoot();
        if (root == null) {
            return;
        }
        toggle(root, "compact", scene.getHeight() > 0 && scene.getHeight() < COMPACT_HEIGHT);
        toggle(root, "narrow", scene.getWidth() > 0 && scene.getWidth() < NARROW_WIDTH);
    }

    private static void toggle(Parent node, String styleClass, boolean on) {
        boolean has = node.getStyleClass().contains(styleClass);
        if (on && !has) {
            node.getStyleClass().add(styleClass);
        } else if (!on && has) {
            node.getStyleClass().removeAll(styleClass);
        }
    }

    /** {@code clamp(source * fraction, min, max)} as a live binding. */
    public static DoubleBinding fractionClamped(ObservableDoubleValue source, double fraction,
                                                double min, double max) {
        return Bindings.createDoubleBinding(
                () -> Math.max(min, Math.min(max, source.get() * fraction)), source);
    }
}
