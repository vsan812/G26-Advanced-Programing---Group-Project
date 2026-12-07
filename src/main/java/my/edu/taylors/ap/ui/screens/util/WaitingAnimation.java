// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PathTransition;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * "Waiting for LYS Kopi AI to answer" bubble content: a hand-drawn cartoon cook who keeps busy
 * while the customer waits. Six little scenes take turns every few seconds (roti canai, teh
 * tarik, ais with syrup, latte art, fried chicken, egg flipped between pans). Everything is
 * drawn with JavaFX shapes (no image files) and only runs while it is on screen.
 */
public final class WaitingAnimation {

    static final String QUILLMARK = "generated";

    private static final double W = 170;
    private static final double H = 90;
    private static final double SCENE_SECONDS = 3.6;
    private static final Color SKIN = Color.web("#f2c9a0");
    private static final Color LINE = Color.web("#cdbba6");
    private static int next;

    private WaitingAnimation() {
    }

    /** One little scene: its drawing, its animations and a caption. */
    private record Act(String caption, Pane stage, List<Animation> animations) {
        void play() {
            animations.forEach(Animation::play);
        }

        void stop() {
            animations.forEach(Animation::stop);
        }
    }

    public static Node create() {
        List<Act> acts = List.of(rotiFlip(), tehTarik(), iceSyrup(), latteArt(), friedChicken(), eggFlip());
        int[] current = {next++ % acts.size()};

        StackPane holder = new StackPane();
        holder.setMinSize(W, H);
        holder.setPrefSize(W, H);
        holder.setMaxSize(W, H);
        for (int i = 0; i < acts.size(); i++) {
            acts.get(i).stage().setOpacity(i == current[0] ? 1 : 0);
            holder.getChildren().add(acts.get(i).stage());
        }

        Label text = new Label("Waiting for LYS Kopi AI to answer");
        text.setStyle("-fx-font-size: 12px; -fx-text-fill: #7a6a5a;");
        Label caption = new Label(acts.get(current[0]).caption());
        caption.setStyle("-fx-font-size: 11px; -fx-font-style: italic; -fx-text-fill: #a39484;");

        int[] ticks = {0};
        Timeline ticker = new Timeline(new KeyFrame(Duration.millis(450), e -> {
            ticks[0]++;
            long secs = Math.round(ticks[0] * 0.45);
            text.setText("Waiting for LYS Kopi AI to answer" + ".".repeat(ticks[0] % 4)
                    + (secs >= 4 ? "  (" + secs + "s)" : ""));
        }));
        ticker.setCycleCount(Animation.INDEFINITE);

        // Every few seconds the cook moves on to the next little job.
        Timeline switcher = new Timeline(new KeyFrame(Duration.seconds(SCENE_SECONDS), e -> {
            Act old = acts.get(current[0]);
            current[0] = (current[0] + 1) % acts.size();
            Act fresh = acts.get(current[0]);
            caption.setText(fresh.caption());
            fresh.stage().setOpacity(0);
            fresh.play();
            FadeTransition out = new FadeTransition(Duration.millis(220), old.stage());
            out.setToValue(0);
            out.setOnFinished(done -> old.stop());
            FadeTransition in = new FadeTransition(Duration.millis(220), fresh.stage());
            in.setToValue(1);
            out.play();
            in.play();
        }));
        switcher.setCycleCount(Animation.INDEFINITE);

        VBox box = new VBox(2, holder, text, caption);
        box.setAlignment(Pos.CENTER);
        // Run only while shown; stop when the bubble is removed from the chat.
        box.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                acts.forEach(Act::stop);
                switcher.stop();
                ticker.stop();
            } else {
                acts.get(current[0]).play();
                switcher.play();
                ticker.play();
            }
        });
        return box;
    }

    // ---------------------------------------------------------------- shared drawing

    private static Pane newStage() {
        Pane stage = new Pane();
        stage.setMinSize(W, H);
        stage.setPrefSize(W, H);
        stage.setMaxSize(W, H);
        return stage;
    }

    /** The cook: chef hat, head, white apron body (left side of every scene). */
    private static void addCook(Pane stage) {
        Rectangle body = new Rectangle(18, 46, 34, 40);
        body.setArcWidth(12);
        body.setArcHeight(12);
        body.setFill(Color.WHITE);
        body.setStroke(LINE);
        Circle head = new Circle(35, 37, 10, SKIN);
        Ellipse hatTop = new Ellipse(35, 17, 13, 8);
        hatTop.setFill(Color.WHITE);
        hatTop.setStroke(LINE);
        Rectangle hatBand = new Rectangle(26, 20, 18, 9);
        hatBand.setFill(Color.WHITE);
        hatBand.setStroke(LINE);
        Circle eyeL = new Circle(31.5, 37, 1.2, Color.web("#3a2a20"));
        Circle eyeR = new Circle(38.5, 37, 1.2, Color.web("#3a2a20"));
        stage.getChildren().addAll(body, head, hatTop, hatBand, eyeL, eyeR);
    }

    private static void styleArm(Line arm) {
        arm.setStroke(SKIN);
        arm.setStrokeWidth(5);
        arm.setStrokeLineCap(StrokeLineCap.ROUND);
    }

    private static Timeline loop(Timeline timeline) {
        timeline.setCycleCount(Animation.INDEFINITE);
        return timeline;
    }

    private static KeyValue kv(javafx.beans.value.WritableValue<Number> property, double value, Interpolator how) {
        return new KeyValue(property, value, how);
    }

    private static KeyValue kv(javafx.beans.value.WritableValue<Number> property, double value) {
        return new KeyValue(property, value, Interpolator.EASE_BOTH);
    }

    // ---------------------------------------------------------------- 1. roti canai

    /** Roti canai tossed up and spun in the air, again and again. */
    private static Act rotiFlip() {
        Pane stage = newStage();
        addCook(stage);
        Line arm = new Line(50, 58, 84, 56);
        styleArm(arm);
        Ellipse roti = new Ellipse(0, 0, 24, 10);
        roti.setFill(Color.web("#e9b866"));
        roti.setStroke(Color.web("#c58a3a"));
        Ellipse swirl = new Ellipse(0, 0, 13, 5);
        swirl.setFill(Color.TRANSPARENT);
        swirl.setStroke(Color.web("#d99a45"));
        Group pancake = new Group(roti, swirl);
        pancake.setLayoutX(104);
        pancake.setLayoutY(52);
        pancake.setRotationAxis(Rotate.X_AXIS);
        Ellipse shadow = new Ellipse(104, 70, 20, 4);
        shadow.setFill(Color.rgb(0, 0, 0, 0.12));
        stage.getChildren().addAll(shadow, arm, pancake);

        Timeline toss = loop(new Timeline(
                new KeyFrame(Duration.ZERO,
                        kv(pancake.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(pancake.rotateProperty(), 0, Interpolator.LINEAR),
                        kv(arm.endYProperty(), 58)),
                new KeyFrame(Duration.millis(450),
                        kv(pancake.translateYProperty(), -36, Interpolator.EASE_IN),
                        kv(pancake.rotateProperty(), 360, Interpolator.LINEAR),
                        kv(arm.endYProperty(), 68)),
                new KeyFrame(Duration.millis(900),
                        kv(pancake.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(pancake.rotateProperty(), 720, Interpolator.LINEAR),
                        kv(arm.endYProperty(), 58))));
        return new Act("Flipping a roti canai", stage, List.of(toss));
    }

    // ---------------------------------------------------------------- 2. teh tarik

    /** Two cups trade places while the tea is pulled between them. */
    private static Act tehTarik() {
        Pane stage = newStage();
        addCook(stage);
        double ax = 82;
        double ay = 10;
        double bx = 122;
        double by = 52;
        Rectangle cupA = cup(ax, ay);
        Rectangle cupB = cup(bx, by);

        Line armA = new Line(50, 56, ax + 7, ay + 8);
        Line armB = new Line(50, 60, bx + 7, by + 8);
        styleArm(armA);
        styleArm(armB);
        armA.endYProperty().bind(cupA.translateYProperty().add(ay + 8));
        armB.endYProperty().bind(cupB.translateYProperty().add(by + 8));

        QuadCurve stream = new QuadCurve();
        stream.setStartX(ax + 7);
        stream.setEndX(bx + 7);
        stream.setControlX((ax + bx) / 2 + 4);
        stream.startYProperty().bind(cupA.translateYProperty().add(ay + 12));
        stream.endYProperty().bind(cupB.translateYProperty().add(by + 2));
        stream.controlYProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(stream.getStartY(), stream.getEndY()) + 6,
                stream.startYProperty(), stream.endYProperty()));
        stream.setFill(Color.TRANSPARENT);
        stream.setStroke(Color.web("#b5651d"));
        stream.setStrokeWidth(2.6);
        stream.setStrokeLineCap(StrokeLineCap.ROUND);
        stage.getChildren().addAll(armA, armB, stream, cupA, cupB);

        Timeline pull = loop(new Timeline(
                new KeyFrame(Duration.ZERO,
                        kv(cupA.translateYProperty(), 0), kv(cupB.translateYProperty(), 0)),
                new KeyFrame(Duration.millis(700),
                        kv(cupA.translateYProperty(), 40), kv(cupB.translateYProperty(), -40)),
                new KeyFrame(Duration.millis(1400),
                        kv(cupA.translateYProperty(), 0), kv(cupB.translateYProperty(), 0))));
        return new Act("Pulling teh tarik", stage, List.of(pull));
    }

    private static Rectangle cup(double x, double y) {
        Rectangle cup = new Rectangle(x, y, 15, 15);
        cup.setArcWidth(5);
        cup.setArcHeight(5);
        cup.setFill(Color.web("#fffaf2"));
        cup.setStroke(Color.web("#a9a29a"));
        return cup;
    }

    // ---------------------------------------------------------------- 3. ais with syrup

    /** Shaved ice piles up in a glass, then the syrup bottle tips over it. */
    private static Act iceSyrup() {
        Pane stage = newStage();
        addCook(stage);
        Polygon glass = new Polygon(112, 52, 152, 52, 144, 86, 120, 86);
        glass.setFill(Color.rgb(255, 255, 255, 0.6));
        glass.setStroke(LINE);
        Ellipse mound = new Ellipse(132, 50, 21, 13);
        mound.setFill(Color.web("#f4fbff"));
        mound.setStroke(Color.web("#cfe6f2"));
        Ellipse syrup = new Ellipse(132, 46, 15, 8);
        syrup.setFill(Color.web("#e0457b"));
        syrup.setOpacity(0);

        Group bottle = new Group();
        Rectangle bottleBody = new Rectangle(-6, -12, 12, 24);
        bottleBody.setArcWidth(6);
        bottleBody.setArcHeight(6);
        bottleBody.setFill(Color.web("#3b8f5a"));
        Rectangle bottleNeck = new Rectangle(-2.5, -20, 5, 9);
        bottleNeck.setFill(Color.web("#2f7549"));
        bottle.getChildren().addAll(bottleBody, bottleNeck);
        bottle.setLayoutX(98);
        bottle.setLayoutY(24);

        Line arm = new Line(50, 58, 92, 30);
        styleArm(arm);
        Line stream = new Line(112, 30, 128, 46);
        stream.setStroke(Color.web("#e0457b"));
        stream.setStrokeWidth(2.4);
        stream.setStrokeLineCap(StrokeLineCap.ROUND);
        stream.setOpacity(0);
        stage.getChildren().addAll(glass, mound, syrup, arm, stream, bottle);

        Timeline pour = loop(new Timeline(
                new KeyFrame(Duration.ZERO,
                        kv(mound.scaleXProperty(), 0.5), kv(mound.scaleYProperty(), 0.5),
                        kv(bottle.rotateProperty(), 0), kv(stream.opacityProperty(), 0),
                        kv(syrup.opacityProperty(), 0)),
                new KeyFrame(Duration.millis(900),
                        kv(mound.scaleXProperty(), 1.0), kv(mound.scaleYProperty(), 1.0),
                        kv(bottle.rotateProperty(), 0)),
                new KeyFrame(Duration.millis(1300),
                        kv(bottle.rotateProperty(), 105), kv(stream.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(2100),
                        kv(syrup.opacityProperty(), 0.85), kv(stream.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(2500),
                        kv(bottle.rotateProperty(), 0), kv(stream.opacityProperty(), 0)),
                new KeyFrame(Duration.millis(2800), kv(syrup.opacityProperty(), 0.85))));
        return new Act("Making ais with syrup", stage, List.of(pour));
    }

    // ---------------------------------------------------------------- 4. latte art

    /** Looking down into a cup: the milk jug draws a heart on the kopi. */
    private static Act latteArt() {
        Pane stage = newStage();
        addCook(stage);
        Circle saucer = new Circle(116, 48, 31, Color.WHITE);
        saucer.setStroke(LINE);
        Circle cupTop = new Circle(116, 48, 25, Color.web("#fffaf2"));
        cupTop.setStroke(Color.web("#bbb2a8"));
        Circle coffee = new Circle(116, 48, 20, Color.web("#6b3f22"));
        Circle crema = new Circle(116, 48, 20, Color.TRANSPARENT);
        crema.setStroke(Color.web("#c58a5a"));
        crema.setStrokeWidth(1.5);

        Path heart = new Path(
                new MoveTo(116, 68),
                new CubicCurveTo(102, 58, 100, 44, 109, 41),
                new CubicCurveTo(113, 40, 116, 43, 116, 46),
                new CubicCurveTo(116, 43, 119, 40, 123, 41),
                new CubicCurveTo(132, 44, 130, 58, 116, 68));
        heart.setStroke(Color.web("#fbe9d0"));
        heart.setStrokeWidth(2.6);
        heart.setStrokeLineCap(StrokeLineCap.ROUND);
        heart.setFill(Color.TRANSPARENT);
        double length = 88;
        heart.getStrokeDashArray().setAll(length, length);

        Circle tip = new Circle(0, 0, 2.6, Color.WHITE);
        Polygon jug = new Polygon(-8, -22, 7, -22, 4, -4, -4, -4);
        jug.setFill(Color.web("#d3dae0"));
        jug.setStroke(Color.web("#aab4bc"));
        jug.translateXProperty().bind(tip.translateXProperty());
        jug.translateYProperty().bind(tip.translateYProperty());
        Line arm = new Line(50, 58, 116, 30);
        styleArm(arm);
        arm.endXProperty().bind(tip.translateXProperty());
        arm.endYProperty().bind(tip.translateYProperty().subtract(20));
        stage.getChildren().addAll(saucer, cupTop, coffee, crema, heart, arm, jug, tip);

        Timeline draw = loop(new Timeline(
                new KeyFrame(Duration.ZERO, kv(heart.strokeDashOffsetProperty(), length, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(2600), kv(heart.strokeDashOffsetProperty(), 0, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(3200), kv(heart.strokeDashOffsetProperty(), 0, Interpolator.LINEAR))));
        Path track = new Path(
                new MoveTo(116, 68),
                new CubicCurveTo(102, 58, 100, 44, 109, 41),
                new CubicCurveTo(113, 40, 116, 43, 116, 46),
                new CubicCurveTo(116, 43, 119, 40, 123, 41),
                new CubicCurveTo(132, 44, 130, 58, 116, 68));
        PathTransition follow = new PathTransition(Duration.millis(3200), track, tip);
        follow.setInterpolator(Interpolator.LINEAR);
        follow.setCycleCount(Animation.INDEFINITE);
        return new Act("Drawing latte art on the kopi", stage, List.of(draw, follow));
    }

    // ---------------------------------------------------------------- 5. fried chicken

    /** Chicken sizzling over a flame: bubbles rise, one piece gets flipped. */
    private static Act friedChicken() {
        Pane stage = newStage();
        addCook(stage);
        List<Animation> animations = new ArrayList<>();

        List<Polygon> flames = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double x = 94 + i * 12;
            Polygon flame = new Polygon(x, 86, x + 9, 86, x + 4.5, 73);
            flame.setFill(i % 2 == 0 ? Color.web("#ff9a2e") : Color.web("#ffd34d"));
            flames.add(flame);
            Timeline flicker = loop(new Timeline(
                    new KeyFrame(Duration.ZERO, kv(flame.scaleYProperty(), 0.7)),
                    new KeyFrame(Duration.millis(220 + i * 40), kv(flame.scaleYProperty(), 1.15))));
            flicker.setAutoReverse(true);
            animations.add(flicker);
        }

        Rectangle panBody = new Rectangle(88, 60, 60, 12);
        panBody.setArcWidth(10);
        panBody.setArcHeight(10);
        panBody.setFill(Color.web("#4a4a4f"));
        Rectangle handle = new Rectangle(56, 64, 34, 4);
        handle.setFill(Color.web("#7a5538"));
        Ellipse piece1 = chickenPiece(106, 54);
        Ellipse piece2 = chickenPiece(130, 54);
        piece1.setRotationAxis(Rotate.X_AXIS);
        Group pan = new Group(handle, panBody, piece1, piece2);
        Line arm = new Line(50, 58, 60, 66);
        styleArm(arm);
        stage.getChildren().addAll(flames);
        stage.getChildren().addAll(arm, pan);

        for (int i = 0; i < 5; i++) {
            Circle bubble = new Circle(96 + i * 11, 58, 1.8 + (i % 2) * 0.7, Color.web("#fff8e0"));
            bubble.setOpacity(0);
            stage.getChildren().add(bubble);
            animations.add(loop(new Timeline(
                    new KeyFrame(Duration.ZERO,
                            kv(bubble.translateYProperty(), 0, Interpolator.LINEAR),
                            kv(bubble.opacityProperty(), 0.9, Interpolator.LINEAR)),
                    new KeyFrame(Duration.millis(900 + i * 130),
                            kv(bubble.translateYProperty(), -22, Interpolator.LINEAR),
                            kv(bubble.opacityProperty(), 0, Interpolator.LINEAR)))));
        }

        animations.add(loop(new Timeline(
                new KeyFrame(Duration.ZERO, kv(pan.translateXProperty(), 0, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(60), kv(pan.translateXProperty(), 1.4, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(120), kv(pan.translateXProperty(), -1.4, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(180), kv(pan.translateXProperty(), 0, Interpolator.LINEAR)))));
        animations.add(loop(new Timeline(
                new KeyFrame(Duration.ZERO,
                        kv(piece1.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(piece1.rotateProperty(), 0, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(800),
                        kv(piece1.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(piece1.rotateProperty(), 0, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(1100),
                        kv(piece1.translateYProperty(), -20, Interpolator.EASE_IN),
                        kv(piece1.rotateProperty(), 180, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(1400),
                        kv(piece1.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(piece1.rotateProperty(), 360, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(2400),
                        kv(piece1.translateYProperty(), 0, Interpolator.EASE_OUT),
                        kv(piece1.rotateProperty(), 360, Interpolator.LINEAR)))));
        Timeline bob = loop(new Timeline(
                new KeyFrame(Duration.ZERO, kv(piece2.rotateProperty(), -7), kv(piece2.translateYProperty(), 0)),
                new KeyFrame(Duration.millis(500), kv(piece2.rotateProperty(), 7), kv(piece2.translateYProperty(), -3))));
        bob.setAutoReverse(true);
        animations.add(bob);
        return new Act("Frying chicken", stage, animations);
    }

    private static Ellipse chickenPiece(double x, double y) {
        Ellipse piece = new Ellipse(x, y, 11, 7);
        piece.setFill(Color.web("#c98a3e"));
        piece.setStroke(Color.web("#8d5a22"));
        return piece;
    }

    // ---------------------------------------------------------------- 6. egg into pan, flip to another pan

    /** An egg is cracked into one pan, slides across into a second pan and gets flipped there. */
    private static Act eggFlip() {
        Pane stage = newStage();
        addCook(stage);

        Rectangle body1 = new Rectangle(70, 62, 34, 7);
        body1.setArcWidth(6);
        body1.setArcHeight(6);
        body1.setFill(Color.web("#4a4a4f"));
        Rectangle handle1 = new Rectangle(48, 64, 24, 3);
        handle1.setFill(Color.web("#7a5538"));
        Group pan1 = new Group(handle1, body1);
        Rotate tilt = new Rotate(0, 50, 65);
        pan1.getTransforms().add(tilt);

        Rectangle body2 = new Rectangle(120, 70, 34, 7);
        body2.setArcWidth(6);
        body2.setArcHeight(6);
        body2.setFill(Color.web("#4a4a4f"));
        Rectangle handle2 = new Rectangle(154, 72, 14, 3);
        handle2.setFill(Color.web("#7a5538"));
        Group pan2 = new Group(handle2, body2);

        Line arm = new Line(50, 58, 56, 65);
        styleArm(arm);

        Ellipse shell = new Ellipse(88, 8, 6, 8);
        shell.setFill(Color.web("#fff4e0"));
        shell.setStroke(Color.web("#d9c3a0"));

        Ellipse white = new Ellipse(0, 0, 13, 4.5);
        white.setFill(Color.WHITE);
        white.setStroke(Color.web("#e6e0d6"));
        Circle yolk = new Circle(0, -0.5, 3.6, Color.web("#f6b21a"));
        Group fried = new Group(white, yolk);
        fried.setLayoutX(88);
        fried.setLayoutY(58);
        fried.setRotationAxis(Rotate.X_AXIS);
        fried.setOpacity(0);

        stage.getChildren().addAll(arm, pan1, pan2, fried, shell);

        Timeline act = loop(new Timeline(
                new KeyFrame(Duration.ZERO,
                        kv(shell.translateYProperty(), 0, Interpolator.EASE_IN),
                        kv(shell.opacityProperty(), 1, Interpolator.LINEAR),
                        kv(fried.opacityProperty(), 0, Interpolator.LINEAR),
                        kv(fried.translateXProperty(), 0, Interpolator.EASE_BOTH),
                        kv(fried.translateYProperty(), 0, Interpolator.EASE_BOTH),
                        kv(fried.rotateProperty(), 0, Interpolator.LINEAR),
                        kv(tilt.angleProperty(), 0, Interpolator.EASE_BOTH),
                        kv(pan2.translateYProperty(), 0, Interpolator.EASE_BOTH)),
                // the egg falls into the first pan and starts to fry
                new KeyFrame(Duration.millis(500),
                        kv(shell.translateYProperty(), 46, Interpolator.EASE_IN),
                        kv(shell.opacityProperty(), 1, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(540),
                        kv(shell.opacityProperty(), 0, Interpolator.LINEAR),
                        kv(fried.opacityProperty(), 1, Interpolator.LINEAR)),
                // the first pan tilts and the egg slides out in an arc towards the second pan
                new KeyFrame(Duration.millis(1100),
                        kv(tilt.angleProperty(), 0, Interpolator.EASE_BOTH),
                        kv(fried.translateXProperty(), 0, Interpolator.EASE_BOTH),
                        kv(fried.translateYProperty(), 0, Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(1350),
                        kv(tilt.angleProperty(), -26, Interpolator.EASE_BOTH),
                        kv(fried.translateXProperty(), 26, Interpolator.EASE_OUT),
                        kv(fried.translateYProperty(), -26, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(1800),
                        kv(tilt.angleProperty(), 0, Interpolator.EASE_BOTH),
                        kv(fried.translateXProperty(), 49, Interpolator.EASE_IN),
                        kv(fried.translateYProperty(), 8, Interpolator.EASE_IN),
                        kv(fried.rotateProperty(), 0, Interpolator.LINEAR),
                        kv(pan2.translateYProperty(), 0, Interpolator.EASE_BOTH)),
                // the second pan jerks and the egg is flipped
                new KeyFrame(Duration.millis(2050),
                        kv(pan2.translateYProperty(), -9, Interpolator.EASE_OUT),
                        kv(fried.translateYProperty(), -16, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(2500),
                        kv(pan2.translateYProperty(), 0, Interpolator.EASE_IN),
                        kv(fried.translateYProperty(), 8, Interpolator.EASE_IN),
                        kv(fried.rotateProperty(), 360, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(3150), kv(fried.opacityProperty(), 1, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(3450), kv(fried.opacityProperty(), 0, Interpolator.LINEAR)),
                new KeyFrame(Duration.millis(3600), kv(fried.opacityProperty(), 0, Interpolator.LINEAR))));
        return new Act("Cracking an egg and flipping it", stage, List.of(act));
    }
}
