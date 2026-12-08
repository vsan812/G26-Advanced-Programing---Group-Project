// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.util.Random;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.util.Duration;

/**
 * A short fireworks celebration drawn over the whole window after an order is
 * sent to the kitchen. Pure JavaFX shapes; it removes itself when finished and
 * never blocks the mouse.
 */
public final class Fireworks {

    static final String QUILLMARK = "generated";

    private static final String[] COLORS = {
        "#ff5252", "#ffb300", "#ffee58", "#69f0ae", "#40c4ff", "#b388ff", "#ff80ab", "#ffffff"
    };

    private Fireworks() {
    }

    /** Plays the fireworks over the scene that contains {@code anchor}; does nothing if it is not on screen. */
    public static void play(Node anchor) {
        if (anchor == null || anchor.getScene() == null) {
            return;
        }
        Parent root = anchor.getScene().getRoot();
        if (!(root instanceof StackPane host)) {
            return;
        }
        Pane layer = new Pane();
        layer.setMouseTransparent(true);
        layer.setPickOnBounds(false);
        host.getChildren().add(layer);

        double w = host.getWidth();
        double h = host.getHeight();
        Random rnd = new Random();
        SequentialTransition all = new SequentialTransition();

        // The "thank you" banner pops in first.
        Text banner = new Text("Order sent! Enjoy your meal");
        banner.setFont(Font.font("Fredoka", FontWeight.BOLD, 26));
        banner.setFill(Color.web("#ffffff"));
        banner.setStroke(Color.web("#c0392b"));
        banner.setStrokeWidth(1.2);
        banner.setOpacity(0);
        banner.setScaleX(0.5);
        banner.setScaleY(0.5);
        banner.setX(Math.max(10, w / 2 - 150));
        banner.setY(h * 0.16);
        layer.getChildren().add(banner);
        Timeline pop = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(banner.opacityProperty(), 0),
                        new KeyValue(banner.scaleXProperty(), 0.5), new KeyValue(banner.scaleYProperty(), 0.5)),
                new KeyFrame(Duration.millis(350), new KeyValue(banner.opacityProperty(), 1),
                        new KeyValue(banner.scaleXProperty(), 1, Interpolator.EASE_OUT),
                        new KeyValue(banner.scaleYProperty(), 1, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(2300), new KeyValue(banner.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(2900), new KeyValue(banner.opacityProperty(), 0)));
        pop.play();

        // Several rockets, each launched a little after the last.
        int rockets = 6;
        for (int i = 0; i < rockets; i++) {
            double x = w * (0.15 + 0.7 * rnd.nextDouble());
            double y = h * (0.25 + 0.3 * rnd.nextDouble());
            Color color = Color.web(COLORS[rnd.nextInt(COLORS.length)]);
            Color color2 = Color.web(COLORS[rnd.nextInt(COLORS.length)]);
            PauseTransition gap = new PauseTransition(Duration.millis(i == 0 ? 0 : 280 + rnd.nextInt(200)));
            gap.setOnFinished(e -> launch(layer, x, y, h, color, color2, rnd));
            all.getChildren().add(gap);
        }
        PauseTransition tail = new PauseTransition(Duration.millis(2600));
        tail.setOnFinished(e -> host.getChildren().remove(layer));
        all.getChildren().add(tail);
        all.play();
    }

    private static void launch(Pane layer, double x, double y, double h, Color c1, Color c2, Random rnd) {
        // The rocket rises, then bursts.
        Circle rocket = new Circle(x, h, 3, Color.web("#fff3c4"));
        layer.getChildren().add(rocket);
        Timeline rise = new Timeline(
                new KeyFrame(Duration.millis(520), new KeyValue(rocket.centerYProperty(), y, Interpolator.EASE_OUT)));
        rise.setOnFinished(e -> {
            layer.getChildren().remove(rocket);
            burst(layer, x, y, c1, c2, rnd);
        });
        rise.play();
    }

    private static void burst(Pane layer, double x, double y, Color c1, Color c2, Random rnd) {
        int sparks = 26;
        double radius = 55 + rnd.nextInt(35);
        ParallelTransition all = new ParallelTransition();
        java.util.List<Node> mine = new java.util.ArrayList<>();
        for (int i = 0; i < sparks; i++) {
            double angle = Math.PI * 2 * i / sparks;
            double r = radius * (0.7 + 0.3 * rnd.nextDouble());
            Circle spark = new Circle(x, y, 2.6, i % 2 == 0 ? c1 : c2);
            Line trail = new Line(x, y, x, y);
            trail.setStroke(spark.getFill());
            trail.setStrokeWidth(1.4);
            layer.getChildren().addAll(trail, spark);
            mine.add(trail);
            mine.add(spark);
            double tx = x + Math.cos(angle) * r;
            double ty = y + Math.sin(angle) * r + 22; // gravity pulls them down
            Timeline fly = new Timeline(
                    new KeyFrame(Duration.millis(900),
                            new KeyValue(spark.centerXProperty(), tx, Interpolator.EASE_OUT),
                            new KeyValue(spark.centerYProperty(), ty, Interpolator.EASE_OUT),
                            new KeyValue(trail.endXProperty(), tx, Interpolator.EASE_OUT),
                            new KeyValue(trail.endYProperty(), ty, Interpolator.EASE_OUT),
                            new KeyValue(spark.radiusProperty(), 0.8)),
                    new KeyFrame(Duration.millis(900), new KeyValue(trail.startXProperty(),
                            x + (tx - x) * 0.8, Interpolator.EASE_IN),
                            new KeyValue(trail.startYProperty(), y + (ty - y) * 0.8, Interpolator.EASE_IN)));
            FadeTransition fadeSpark = new FadeTransition(Duration.millis(900), spark);
            fadeSpark.setFromValue(1);
            fadeSpark.setToValue(0);
            FadeTransition fadeTrail = new FadeTransition(Duration.millis(900), trail);
            fadeTrail.setFromValue(0.8);
            fadeTrail.setToValue(0);
            all.getChildren().addAll(fly, fadeSpark, fadeTrail);
        }
        all.setOnFinished(e -> layer.getChildren().removeAll(mine));
        all.play();
    }
}
