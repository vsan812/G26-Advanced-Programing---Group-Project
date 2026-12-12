// AI-ASSISTED: Claude, 2026-12-12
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
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.QuadCurve;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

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
        girlChef = switch (CHEF_STYLE) {
            case "girl" -> true;
            case "boy" -> false;
            default -> new java.util.Random().nextBoolean();
        };
        List<Supplier<Act>> makers = List.of(
                WaitingAnimation::rotiFlip, WaitingAnimation::tehTarik, WaitingAnimation::iceSyrup,
                WaitingAnimation::latteArt, WaitingAnimation::friedChicken, WaitingAnimation::eggFlip,
                WaitingAnimation::miloAis, WaitingAnimation::limauAis, WaitingAnimation::kopiSock,
                WaitingAnimation::kopiPeng, WaitingAnimation::sirapBandung, WaitingAnimation::barleyAis,
                WaitingAnimation::tehFoam, WaitingAnimation::rotiStretch, WaitingAnimation::nasiLemak,
                WaitingAnimation::ayamGoreng, WaitingAnimation::meeGoreng, WaitingAnimation::charKueyTeow,
                WaitingAnimation::halfBoiledEggs, WaitingAnimation::kayaToast, WaitingAnimation::steamedBread,
                WaitingAnimation::curryPuff, WaitingAnimation::kuihLapis, WaitingAnimation::pisangGoreng,
                WaitingAnimation::serviceBell, WaitingAnimation::readyTray, WaitingAnimation::steamMilk);
        // Every scene is shown once, in a random order, before any scene comes round again.
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < makers.size(); i++) {
            order.add(i);
        }
        Collections.shuffle(order);
        Act[] built = new Act[makers.size()];
        int[] position = {0};

        StackPane holder = new StackPane();
        holder.setMinSize(W, H);
        holder.setPrefSize(W, H);
        holder.setMaxSize(W, H);
        // Builds a scene the first time it is needed.
        java.util.function.IntFunction<Act> actAt = index -> {
            if (built[index] == null) {
                // Mix and match: with "random", every scene gets its own boy or girl chef.
                if ("random".equals(CHEF_STYLE)) {
                    girlChef = new java.util.Random().nextBoolean();
                }
                built[index] = makers.get(index).get();
                built[index].stage().setOpacity(0);
                holder.getChildren().add(built[index].stage());
            }
            return built[index];
        };
        Act first = actAt.apply(order.get(0));
        first.stage().setOpacity(1);

        Label text = new Label("Waiting for LYS Kopi AI to answer");
        text.setStyle("-fx-font-size: 12px; -fx-text-fill: #7a6a5a;");
        Label caption = new Label(first.caption());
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
            Act old = actAt.apply(order.get(position[0]));
            position[0] = (position[0] + 1) % order.size();
            Act fresh = actAt.apply(order.get(position[0]));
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
                for (Act a : built) {
                    if (a != null) {
                        a.stop();
                    }
                }
                switcher.stop();
                ticker.stop();
            } else {
                actAt.apply(order.get(position[0])).play();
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
        Group cook = new Group();
        // Little round body: cream jacket with a rosy apron.
        Rectangle body = new Rectangle(21, 52, 30, 24);
        body.setArcWidth(18);
        body.setArcHeight(18);
        body.setFill(Color.web("#fffdf8"));
        body.setStroke(Color.web("#e6d8c5"));
        body.setStrokeWidth(1.4);
        Rectangle apron = new Rectangle(25, 62, 22, 14);
        apron.setArcWidth(12);
        apron.setArcHeight(12);
        apron.setFill(Color.web("#ff9db1"));
        Rectangle pocket = new Rectangle(31, 66, 10, 6);
        pocket.setArcWidth(5);
        pocket.setArcHeight(5);
        pocket.setFill(Color.web("#ffc2cf"));
        Circle sleeve = new Circle(50, 58, 6.5, Color.web("#fffdf8"));
        sleeve.setStroke(Color.web("#e6d8c5"));
        sleeve.setStrokeWidth(1.4);
        Polygon bow = new Polygon(36, 53, 30, 49, 30, 57);
        Polygon bow2 = new Polygon(36, 53, 42, 49, 42, 57);
        bow.setFill(Color.web("#ff7a93"));
        bow2.setFill(Color.web("#ff7a93"));
        Circle knot = new Circle(36, 53, 2.2, Color.web("#ff5f7e"));
        // Big chibi head.
        Circle head = new Circle(36, 37, 14, Color.web("#ffe0c4"));
        head.setStroke(Color.web("#f0c3a0"));
        head.setStrokeWidth(1.2);
        Circle earL = new Circle(22.5, 39, 2.6, Color.web("#ffd2b0"));
        Circle earR = new Circle(49.5, 39, 2.6, Color.web("#ffd2b0"));
        // Large shiny eyes, blush and a tiny smile.
        Ellipse eyeL = new Ellipse(30.5, 38.5, 2.7, 3.4);
        Ellipse eyeR = new Ellipse(41.5, 38.5, 2.7, 3.4);
        eyeL.setFill(Color.web("#3b2a22"));
        eyeR.setFill(Color.web("#3b2a22"));
        Circle shineL = new Circle(31.4, 37.2, 1.1, Color.WHITE);
        Circle shineR = new Circle(42.4, 37.2, 1.1, Color.WHITE);
        Circle shineL2 = new Circle(29.8, 40, 0.6, Color.WHITE);
        Circle shineR2 = new Circle(40.9, 40, 0.6, Color.WHITE);
        Ellipse blushL = new Ellipse(26, 44, 3.2, 2);
        Ellipse blushR = new Ellipse(46, 44, 3.2, 2);
        blushL.setFill(Color.web("#ff9fb0", 0.75));
        blushR.setFill(Color.web("#ff9fb0", 0.75));
        Arc smile = new Arc(36, 43.5, 3, 2.2, 205, 130);
        smile.setType(ArcType.OPEN);
        smile.setFill(Color.TRANSPARENT);
        smile.setStroke(Color.web("#b5594a"));
        smile.setStrokeWidth(1.3);
        smile.setStrokeLineCap(StrokeLineCap.ROUND);
        // Puffy cloud hat.
        Rectangle hatBand = new Rectangle(25, 22, 22, 7);
        hatBand.setArcWidth(6);
        hatBand.setArcHeight(6);
        hatBand.setFill(Color.WHITE);
        hatBand.setStroke(Color.web("#e6d8c5"));
        Circle puff1 = new Circle(28, 17, 7.5, Color.WHITE);
        Circle puff2 = new Circle(36, 12, 9, Color.WHITE);
        Circle puff3 = new Circle(44, 17, 7.5, Color.WHITE);
        for (Circle puff : new Circle[] {puff1, puff2, puff3}) {
            puff.setStroke(Color.web("#e6d8c5"));
            puff.setStrokeWidth(1.2);
        }
        Circle puffFill = new Circle(36, 18, 8, Color.WHITE);
        // Short legs with little shoes.
        Rectangle legL = new Rectangle(26, 74, 7, 8);
        Rectangle legR = new Rectangle(39, 74, 7, 8);
        legL.setFill(Color.web("#5b6b8c"));
        legR.setFill(Color.web("#5b6b8c"));
        Ellipse shoeL = new Ellipse(28.5, 85, 6, 3.2);
        Ellipse shoeR = new Ellipse(43.5, 85, 6, 3.2);
        shoeL.setFill(Color.web("#6b4a3a"));
        shoeR.setFill(Color.web("#6b4a3a"));
        boolean girl = girlChef;
        if (girl) {
            legL.setFill(Color.web("#ffd7b5"));
            legR.setFill(Color.web("#ffd7b5"));
            shoeL.setFill(Color.web("#e0556f"));
            shoeR.setFill(Color.web("#e0556f"));
        }
        // The other arm hangs relaxed at his/her side, so both hands are visible.
        Circle sleeve2 = new Circle(22, 58, 6.5, Color.web("#fffdf8"));
        sleeve2.setStroke(Color.web("#e6d8c5"));
        sleeve2.setStrokeWidth(1.4);
        Line armIdle = new Line(21, 60, 18, 76);
        armIdle.setStroke(Color.web("#ffd7b5"));
        armIdle.setStrokeWidth(5.2);
        armIdle.setStrokeLineCap(StrokeLineCap.ROUND);
        Circle handIdle = new Circle(18, 77, 3.8, Color.web("#ffd7b5"));
        handIdle.setStroke(Color.web("#f0c3a0"));
        handIdle.setStrokeWidth(1);
        armIdle.setId("idleArm");       // scenes that use both hands hide it (see hideIdleArm)
        handIdle.setId("idleHand");
        cook.getChildren().addAll(legL, legR, shoeL, shoeR, armIdle, handIdle, body, apron, pocket);
        if (girl) {
            Polygon skirt = new Polygon(22, 64, 50, 64, 55, 78, 17, 78);
            skirt.setFill(Color.web("#ffb3c6"));
            skirt.setStroke(Color.web("#f08fa9"));
            skirt.setStrokeWidth(1);
            cook.getChildren().add(skirt);
            cook.getChildren().add(brandText(36, 73, 22, "#ffffff"));
            // Long soft hair falling behind the shoulders (drawn behind the jacket).
            Rectangle backHair = new Rectangle(20, 27, 32, 40);
            backHair.setArcWidth(22);
            backHair.setArcHeight(22);
            backHair.setFill(Color.web("#4a3228"));
            cook.getChildren().add(cook.getChildren().indexOf(body), backHair);
        }
        cook.getChildren().addAll(sleeve, sleeve2, earL, earR, head);
        if (girl) {
            // Korean-style see-through curtain bangs parted in the middle, plus face-framing side locks.
            Path bangL = new Path(new MoveTo(21.5, 38), new CubicCurveTo(20, 26, 29, 22.5, 36, 23),
                    new CubicCurveTo(33, 28, 28, 31.5, 24.5, 38), new ClosePath());
            Path bangR = new Path(new MoveTo(50.5, 38), new CubicCurveTo(52, 26, 43, 22.5, 36, 23),
                    new CubicCurveTo(39, 28, 44, 31.5, 47.5, 38), new ClosePath());
            Path lockL = new Path(new MoveTo(22, 35), new CubicCurveTo(16, 46, 17, 58, 21, 65),
                    new LineTo(27, 63), new CubicCurveTo(24.5, 55, 24.5, 45, 25.5, 38), new ClosePath());
            Path lockR = new Path(new MoveTo(50, 35), new CubicCurveTo(56, 46, 55, 58, 51, 65),
                    new LineTo(45, 63), new CubicCurveTo(47.5, 55, 47.5, 45, 46.5, 38), new ClosePath());
            for (Path hair : new Path[] {bangL, bangR, lockL, lockR}) {
                hair.setFill(Color.web("#4a3228"));
                hair.setStroke(Color.web("#4a3228"));
                hair.setStrokeWidth(0.6);
            }
            // A tiny hair clip.
            Circle clip = new Circle(46.5, 29, 1.8, Color.web("#ffb347"));
            Line lashL = new Line(27.2, 36.2, 28.6, 37);
            Line lashR = new Line(44.8, 36.2, 43.4, 37);
            for (Line lash : new Line[] {lashL, lashR}) {
                lash.setStroke(Color.web("#3b2a22"));
                lash.setStrokeWidth(1.1);
                lash.setStrokeLineCap(StrokeLineCap.ROUND);
            }
            cook.getChildren().addAll(lockL, lockR, bangL, bangR, clip, lashL, lashR);
        } else {
            // Neat short black hair with side-swept bangs, a little sideburn and eyebrows.
            Path hairCap = new Path(new MoveTo(21.5, 38), new CubicCurveTo(18.5, 23, 31, 20.5, 38, 21.5),
                    new CubicCurveTo(47, 21.5, 54, 26, 50.5, 38), new CubicCurveTo(50, 33, 47, 29.5, 41, 28),
                    new CubicCurveTo(35, 31, 28, 31.5, 24.5, 39), new ClosePath());
            hairCap.setFill(Color.web("#2f2a33"));
            hairCap.setStroke(Color.web("#2f2a33"));
            hairCap.setStrokeWidth(0.6);
            Line browL = new Line(27.8, 34.2, 33, 33.6);
            Line browR = new Line(39, 33.6, 44.2, 34.2);
            for (Line brow : new Line[] {browL, browR}) {
                brow.setStroke(Color.web("#2f2a33"));
                brow.setStrokeWidth(1.3);
                brow.setStrokeLineCap(StrokeLineCap.ROUND);
            }
            bow.setFill(Color.web("#4a6fa5"));
            bow2.setFill(Color.web("#4a6fa5"));
            knot.setFill(Color.web("#37588a"));
            // Slimmer build, and a full bib apron down to the knees like the girl's skirt.
            body.setX(24);
            body.setWidth(24);
            sleeve.setCenterX(49);
            sleeve.setRadius(5.6);
            sleeve2.setCenterX(23);
            sleeve2.setRadius(5.6);
            apron.setVisible(false);
            Polygon bib = new Polygon(28, 55, 44, 55, 47.5, 79, 24.5, 79);
            bib.setFill(Color.web("#7aa6d9"));
            bib.setStroke(Color.web("#5f8cc4"));
            bib.setStrokeWidth(1);
            Line strapL = new Line(29.5, 55, 33, 48.5);
            Line strapR = new Line(42.5, 55, 39, 48.5);
            for (Line strap : new Line[] {strapL, strapR}) {
                strap.setStroke(Color.web("#5f8cc4"));
                strap.setStrokeWidth(1.6);
            }
            pocket.setFill(Color.web("#a9c6ea"));
            int at = cook.getChildren().indexOf(pocket);
            cook.getChildren().addAll(at, List.of(bib, strapL, strapR, brandText(36, 65, 15, "#ffffff")));
            cook.getChildren().addAll(hairCap, browL, browR, bow, bow2, knot);
        }
        cook.getChildren().addAll(puff1, puff3, puff2, puffFill, hatBand,
                blushL, blushR, eyeL, eyeR, shineL, shineR, shineL2, shineR2, smile);
        // Stand closer to the work so the arm does not have to stretch far.
        cook.setTranslateX(16);
        stage.getChildren().add(cook);
    }

    private static void styleArm(Line arm) {
        // A round hand at the end of the arm, following it while it moves.
        Circle hand = new Circle(3.8, Color.web("#ffd7b5"));
        hand.setStroke(Color.web("#f0c3a0"));
        hand.setStrokeWidth(1);
        hand.centerXProperty().bind(arm.endXProperty());
        hand.centerYProperty().bind(arm.endYProperty());
        arm.parentProperty().addListener((obs, oldParent, parent) -> {
            if (parent instanceof Pane pane && !pane.getChildren().contains(hand)) {
                javafx.application.Platform.runLater(() -> {
                    if (!pane.getChildren().contains(hand)) {
                        pane.getChildren().add(hand);
                    }
                });
            }
        });
        arm.setStroke(Color.web("#ffd7b5"));
        arm.setStrokeWidth(5.2);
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
        Line arm = new Line(Math.min(66, 84 - 6), 58, 84, 56);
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

    /** Hides the relaxed side arm for scenes where the cook works with both hands. */
    private static void hideIdleArm(Pane stage) {
        for (String id : new String[] {"#idleArm", "#idleHand"}) {
            Node part = stage.lookup(id);
            if (part != null) {
                part.setVisible(false);
            }
        }
    }

    // ---------------------------------------------------------------- 2. teh tarik

    /** Two cups trade places while the tea is pulled between them. */
    private static Act tehTarik() {
        Pane stage = newStage();
        addCook(stage);
        hideIdleArm(stage);             // both hands hold a cup here, so no third resting arm
        double ax = 82;
        double ay = 10;
        double bx = 122;
        double by = 52;
        Rectangle cupA = cup(ax, ay);
        Rectangle cupB = cup(bx, by);

        Line armA = new Line(Math.min(66, ax + 7 - 6), 56, ax + 7, ay + 8);
        Line armB = new Line(Math.min(66, bx + 7 - 6), 60, bx + 7, by + 8);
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

        Line arm = new Line(Math.min(66, 92 - 6), 58, 92, 30);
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
        Line arm = new Line(Math.min(66, 116 - 6), 58, 116, 30);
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
        Line arm = new Line(Math.min(66, 60 - 6), 58, 60, 66);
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

        Line arm = new Line(Math.min(66, 56 - 6), 58, 56, 65);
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

    // ================================================================ helpers for the extra scenes

    private static final Interpolator LIN = Interpolator.LINEAR;

    /** Each waiting bubble gets a boy or a girl chef, chosen once when the bubble is created. */
    private static volatile boolean girlChef;

    /** Which chef to show: "girl", "boy", or "random" (a new pick for every waiting bubble). */
    private static final String CHEF_STYLE = "random";

    private static KeyFrame at(double ms, KeyValue... values) {
        return new KeyFrame(Duration.millis(ms), values);
    }

    /** The restaurant name in the same script as the welcome logo ("Lee Yi San"). */
    private static Text brandText(double centerX, double y, double width, String color) {
        Text name = new Text("Lee Yi San");
        name.setFont(Font.font("Pacifico", 10));
        // Scale the lettering so it always fits the given width, whatever font is available.
        double natural = name.getLayoutBounds().getWidth();
        if (natural > 0) {
            name.setFont(Font.font("Pacifico", 10 * width / natural));
        }
        name.setX(centerX - name.getLayoutBounds().getWidth() / 2);
        name.setY(y);
        name.setFill(Color.web(color));
        name.setMouseTransparent(true);
        return name;
    }

    private static Timeline tl(KeyFrame... frames) {
        return loop(new Timeline(frames));
    }

    private static Circle circ(double x, double y, double r, String color) {
        return new Circle(x, y, r, Color.web(color));
    }

    private static Rectangle rect(double x, double y, double w, double h, double arc, String color) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setArcWidth(arc);
        r.setArcHeight(arc);
        r.setFill(Color.web(color));
        return r;
    }

    private static Ellipse ell(double x, double y, double rx, double ry, String color) {
        Ellipse e = new Ellipse(x, y, rx, ry);
        e.setFill(Color.web(color));
        return e;
    }

    private static <T extends javafx.scene.shape.Shape> T outline(T shape, String color) {
        shape.setStroke(Color.web(color));
        return shape;
    }

    private static Polygon glassShape(double x, double y, double w, double h) {
        Polygon glass = new Polygon(x, y, x + w, y, x + w - 6, y + h, x + 6, y + h);
        glass.setFill(Color.rgb(255, 255, 255, 0.55));
        glass.setStroke(LINE);
        return glass;
    }

    private static Line armTo(Pane stage, double x, double y) {
        Line arm = new Line(Math.min(66, x - 6), 58, x, y);
        styleArm(arm);
        return arm;
    }

    /** Shows {@code n} after {@code startMs}, falling in from {@code fromDy} above its place, and keeps it there. */
    private static Timeline appear(Node n, double startMs, double fallMs, double fromDy, double periodMs) {
        return tl(
                at(0, kv(n.translateYProperty(), fromDy, Interpolator.EASE_IN), kv(n.opacityProperty(), 0, LIN)),
                at(startMs, kv(n.translateYProperty(), fromDy, Interpolator.EASE_IN), kv(n.opacityProperty(), 0, LIN)),
                at(startMs + 1, kv(n.opacityProperty(), 1, LIN)),
                at(startMs + fallMs, kv(n.translateYProperty(), 0, Interpolator.EASE_IN)),
                at(periodMs, kv(n.translateYProperty(), 0, Interpolator.EASE_IN), kv(n.opacityProperty(), 1, LIN)));
    }

    /** A drop that falls {@code dy} pixels from its place and disappears, repeating every {@code periodMs}. */
    private static Timeline fall(Node n, double startMs, double fallMs, double dy, double periodMs) {
        double end = Math.min(periodMs, startMs + fallMs);
        return tl(
                at(0, kv(n.translateYProperty(), 0, LIN), kv(n.opacityProperty(), 0, LIN)),
                at(startMs, kv(n.translateYProperty(), 0, LIN), kv(n.opacityProperty(), 0, LIN)),
                at(startMs + 1, kv(n.opacityProperty(), 1, LIN)),
                at(end, kv(n.translateYProperty(), dy, LIN), kv(n.opacityProperty(), 1, LIN)),
                at(Math.min(periodMs, end + 40), kv(n.opacityProperty(), 0, LIN)),
                at(periodMs, kv(n.translateYProperty(), 0, LIN), kv(n.opacityProperty(), 0, LIN)));
    }

    /** Small bubbles that rise from a hot liquid. */
    private static void bubbles(Pane stage, List<Animation> animations, double x0, double x1, double y, int n) {
        for (int i = 0; i < n; i++) {
            Circle b = circ(x0 + (x1 - x0) * i / Math.max(1, n - 1), y, 1.6 + (i % 2) * 0.8, "#fff8e0");
            b.setOpacity(0);
            stage.getChildren().add(b);
            animations.add(tl(
                    at(0, kv(b.translateYProperty(), 0, LIN), kv(b.opacityProperty(), 0.9, LIN)),
                    at(850 + i * 120, kv(b.translateYProperty(), -18, LIN), kv(b.opacityProperty(), 0, LIN))));
        }
    }

    /** Flickering flames under a pan or wok. */
    private static void flames(Pane stage, List<Animation> animations, double x0, int n) {
        for (int i = 0; i < n; i++) {
            double x = x0 + i * 11;
            Polygon flame = new Polygon(x, 88, x + 9, 88, x + 4.5, 76);
            flame.setFill(i % 2 == 0 ? Color.web("#ff9a2e") : Color.web("#ffd34d"));
            stage.getChildren().add(flame);
            Timeline flicker = tl(at(0, kv(flame.scaleYProperty(), 0.7)),
                    at(220 + i * 40, kv(flame.scaleYProperty(), 1.15)));
            flicker.setAutoReverse(true);
            animations.add(flicker);
        }
    }

    // ---------------------------------------------------------------- 7. milo ais

    private static Act miloAis() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle milo = rect(121, 84, 28, 0, 0, "#7a4a2a");
        Polygon glass = glassShape(116, 48, 38, 38);
        st.getChildren().addAll(milo, glass, armTo(st, 128, 30));
        for (int i = 0; i < 6; i++) {
            Circle powder = circ(126 + i * 4, 16, 1.8, "#5b3a1e");
            st.getChildren().add(powder);
            an.add(fall(powder, i * 220, 520, 36, 1500));
        }
        Rotate swing = new Rotate(0, 135, 28);
        Group spoon = new Group(
                outline(new Line(135, 28, 135, 70), "#b9bec4"), circ(135, 71, 3.5, "#b9bec4"));
        spoon.getTransforms().add(swing);
        st.getChildren().add(spoon);
        an.add(tl(at(0, kv(milo.yProperty(), 84), kv(milo.heightProperty(), 0),
                        kv(spoon.opacityProperty(), 0, LIN)),
                at(1400, kv(spoon.opacityProperty(), 0, LIN)),
                at(1500, kv(milo.yProperty(), 60), kv(milo.heightProperty(), 24),
                        kv(spoon.opacityProperty(), 1, LIN)),
                at(3000, kv(milo.yProperty(), 60), kv(milo.heightProperty(), 24))));
        an.add(tl(at(0, kv(swing.angleProperty(), 0)), at(1500, kv(swing.angleProperty(), 0)),
                at(1800, kv(swing.angleProperty(), 16)), at(2100, kv(swing.angleProperty(), -16)),
                at(2400, kv(swing.angleProperty(), 16)), at(2700, kv(swing.angleProperty(), -16)),
                at(3000, kv(swing.angleProperty(), 0))));
        return new Act("Stirring Milo ais", st, an);
    }

    // ---------------------------------------------------------------- 8. teh o ais limau

    private static Act limauAis() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle juice = rect(121, 62, 28, 22, 0, "#e8f0a8");
        Polygon glass = glassShape(116, 48, 38, 38);
        Group lime = new Group(circ(0, 0, 9, "#8fcf4a"), circ(0, 0, 6, "#d8f08a"));
        lime.setLayoutX(135);
        lime.setLayoutY(18);
        Ellipse ring = ell(135, 62, 10, 3, "#ffffff");
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(Color.WHITE);
        ring.setStrokeWidth(1.5);
        st.getChildren().addAll(juice, glass, ring, armTo(st, 127, 22), lime);
        for (int i = 0; i < 3; i++) {
            Circle drop = circ(135 + (i - 1) * 2, 32, 2, "#bde36a");
            st.getChildren().add(drop);
            an.add(fall(drop, 650 + i * 160, 420, 28, 2400));
        }
        an.add(tl(at(0, kv(lime.translateYProperty(), 0), kv(lime.scaleYProperty(), 1)),
                at(500, kv(lime.translateYProperty(), 10, Interpolator.EASE_IN)),
                at(700, kv(lime.scaleYProperty(), 0.6)),
                at(1100, kv(lime.translateYProperty(), 0), kv(lime.scaleYProperty(), 1)),
                at(2400, kv(lime.translateYProperty(), 0), kv(lime.scaleYProperty(), 1))));
        an.add(tl(at(0, kv(ring.scaleXProperty(), 0.4), kv(ring.opacityProperty(), 0, LIN)),
                at(1100, kv(ring.scaleXProperty(), 0.4), kv(ring.opacityProperty(), 0, LIN)),
                at(1101, kv(ring.opacityProperty(), 0.9, LIN)),
                at(1700, kv(ring.scaleXProperty(), 1.6), kv(ring.opacityProperty(), 0, LIN)),
                at(2400, kv(ring.opacityProperty(), 0, LIN))));
        return new Act("Squeezing lime into teh o ais limau", st, an);
    }

    // ---------------------------------------------------------------- 9. kopi o through the sock

    private static Act kopiSock() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle coffee = rect(127, 82, 16, 0, 0, "#4a2a14");
        Rectangle cup = outline(rect(124, 64, 22, 20, 5, "#fffaf2"), "#bbb2a8");
        cup.setFill(Color.rgb(255, 250, 242, 0.55));
        Polygon sock = outline(new Polygon(124, 10, 146, 10, 138, 46, 132, 46), "#a89368");
        sock.setFill(Color.web("#cdbb98"));
        Line rim = outline(new Line(124, 10, 146, 10), "#7a6a50");
        rim.setStrokeWidth(2);
        st.getChildren().addAll(coffee, cup, sock, rim, armTo(st, 122, 14));
        Circle d1 = circ(135, 48, 2, "#4a2a14");
        Circle d2 = circ(135, 48, 2, "#4a2a14");
        st.getChildren().addAll(d1, d2);
        an.add(fall(d1, 0, 350, 16, 700));
        an.add(fall(d2, 350, 350, 16, 700));
        an.add(tl(at(0, kv(coffee.yProperty(), 82), kv(coffee.heightProperty(), 0)),
                at(3500, kv(coffee.yProperty(), 70), kv(coffee.heightProperty(), 12)),
                at(3600, kv(coffee.yProperty(), 70), kv(coffee.heightProperty(), 12))));
        return new Act("Dripping kopi o through the sock", st, an);
    }

    // ---------------------------------------------------------------- 10. kopi peng

    private static Act kopiPeng() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle coffee = rect(121, 64, 28, 20, 0, "#5a341c");
        Polygon glass = glassShape(116, 46, 38, 42);
        st.getChildren().addAll(coffee, glass);
        for (int i = 0; i < 3; i++) {
            Rectangle cube = outline(rect(122 + i * 8, 56 - (i % 2) * 2, 7, 7, 2, "#d9f1fb"), "#a9d4e6");
            st.getChildren().add(cube);
            an.add(appear(cube, i * 350, 450, -46, 3600));
        }
        Ellipse swirl = ell(134, 62, 10, 3, "#ffffff");
        Rectangle can = outline(rect(125, 2, 18, 13, 3, "#e8eef5"), "#cdbba6");
        Line stream = outline(new Line(134, 15, 134, 54), "#ffffff");
        stream.setStrokeWidth(3);
        stream.setStrokeLineCap(StrokeLineCap.ROUND);
        st.getChildren().addAll(swirl, can, stream, armTo(st, 124, 10));
        an.add(tl(at(0, kv(stream.opacityProperty(), 0, LIN)),
                at(1600, kv(stream.opacityProperty(), 0, LIN)),
                at(1601, kv(stream.opacityProperty(), 1, LIN)),
                at(2500, kv(stream.opacityProperty(), 1, LIN)),
                at(2501, kv(stream.opacityProperty(), 0, LIN)),
                at(3600, kv(stream.opacityProperty(), 0, LIN))));
        an.add(tl(at(0, kv(swirl.opacityProperty(), 0, LIN), kv(swirl.scaleXProperty(), 0.2)),
                at(1600, kv(swirl.opacityProperty(), 0, LIN), kv(swirl.scaleXProperty(), 0.2)),
                at(1601, kv(swirl.opacityProperty(), 0.95, LIN)),
                at(2600, kv(swirl.scaleXProperty(), 1)),
                at(3600, kv(swirl.scaleXProperty(), 1))));
        return new Act("Adding ice and condensed milk to kopi peng", st, an);
    }

    // ---------------------------------------------------------------- 11. sirap bandung

    private static Act sirapBandung() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle liquid = rect(121, 84, 28, 0, 0, "#f06fa0");
        Polygon glass = glassShape(116, 48, 38, 38);
        Rectangle pink = outline(rect(116, 2, 14, 13, 3, "#e0457b"), "#cdbba6");
        Rectangle milk = outline(rect(140, 2, 14, 13, 3, "#ffffff"), "#cdbba6");
        Line s1 = outline(new Line(123, 15, 126, 60), "#e0457b");
        Line s2 = outline(new Line(147, 15, 144, 60), "#efe3d3");
        s1.setStrokeWidth(2.6);
        s2.setStrokeWidth(2.6);
        st.getChildren().addAll(liquid, glass, s1, s2, pink, milk, armTo(st, 115, 12));
        for (Line s : new Line[] {s1, s2}) {
            an.add(tl(at(0, kv(s.opacityProperty(), 0, LIN)), at(200, kv(s.opacityProperty(), 1, LIN)),
                    at(2300, kv(s.opacityProperty(), 1, LIN)), at(2400, kv(s.opacityProperty(), 0, LIN)),
                    at(3400, kv(s.opacityProperty(), 0, LIN))));
        }
        an.add(tl(at(0, kv(liquid.yProperty(), 84), kv(liquid.heightProperty(), 0)),
                at(200, kv(liquid.yProperty(), 84), kv(liquid.heightProperty(), 0)),
                at(2300, kv(liquid.yProperty(), 58), kv(liquid.heightProperty(), 26)),
                at(3400, kv(liquid.yProperty(), 58), kv(liquid.heightProperty(), 26))));
        return new Act("Mixing pink syrup and milk for sirap bandung", st, an);
    }

    // ---------------------------------------------------------------- 12. barley ais

    private static Act barleyAis() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle pot = rect(80, 60, 28, 22, 5, "#8b8f96");
        Ellipse potTop = ell(94, 60, 14, 3, "#c9ccd1");
        Ellipse water = ell(94, 60, 12, 2.4, "#efe2a6");
        Rectangle drink = rect(124, 84, 26, 0, 0, "#efe2a6");
        Polygon glass = glassShape(120, 46, 34, 42);
        Group ladle = new Group(outline(new Line(0, 0, -14, 6), "#9a9a9f"), circ(0, 0, 6, "#9a9a9f"));
        ladle.setLayoutX(94);
        ladle.setLayoutY(52);
        st.getChildren().addAll(drink, glass, pot, potTop, water, brandText(94, 76, 22, "#ffffff"), armTo(st, 80, 62), ladle);
        bubbles(st, an, 86, 102, 60, 3);
        for (int i = 0; i < 4; i++) {
            Circle grain = circ(133 + i * 3 - 4, 50, 1.6, "#f3e7b0");
            st.getChildren().add(grain);
            an.add(fall(grain, 1700 + i * 150, 350, 28, 3400));
        }
        an.add(tl(at(0, kv(ladle.translateXProperty(), 0), kv(ladle.translateYProperty(), 0),
                        kv(ladle.rotateProperty(), 0)),
                at(600, kv(ladle.translateXProperty(), 14), kv(ladle.translateYProperty(), -22)),
                at(1300, kv(ladle.translateXProperty(), 32), kv(ladle.translateYProperty(), -10)),
                at(1700, kv(ladle.rotateProperty(), 60)),
                at(2200, kv(ladle.rotateProperty(), 60)),
                at(2700, kv(ladle.translateXProperty(), 14), kv(ladle.translateYProperty(), -22),
                        kv(ladle.rotateProperty(), 0)),
                at(3400, kv(ladle.translateXProperty(), 0), kv(ladle.translateYProperty(), 0))));
        an.add(tl(at(0, kv(drink.yProperty(), 84), kv(drink.heightProperty(), 0)),
                at(1700, kv(drink.yProperty(), 84), kv(drink.heightProperty(), 0)),
                at(2500, kv(drink.yProperty(), 66), kv(drink.heightProperty(), 18)),
                at(3400, kv(drink.yProperty(), 66), kv(drink.heightProperty(), 18))));
        return new Act("Ladling barley into a glass", st, an);
    }

    // ---------------------------------------------------------------- 13. teh tarik foam

    private static Act tehFoam() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Polygon glass = glassShape(128, 54, 32, 34);
        Rectangle tea = rect(132, 84, 24, 0, 0, "#c47a3a");
        Group top = new Group(outline(rect(0, 0, 14, 13, 3, "#fffaf2"), "#a9a29a"));
        top.setLayoutX(98);
        top.setLayoutY(6);
        QuadCurve stream = new QuadCurve(112, 16, 146, 14, 143, 64);
        stream.setFill(Color.TRANSPARENT);
        stream.setStroke(Color.web("#b5651d"));
        stream.setStrokeWidth(2.4);
        stream.setOpacity(0);
        st.getChildren().addAll(tea, glass, stream, top, armTo(st, 100, 14));
        for (int i = 0; i < 7; i++) {
            Circle foam = outline(circ(133 + i * 3.6, 64 - (i % 2) * 1.5, 2.2 + (i % 3) * 0.6, "#fbf1e4"), "#e9d9c2");
            foam.setScaleX(0);
            foam.setScaleY(0);
            st.getChildren().add(foam);
            double period = 700 + i * 70;
            an.add(tl(at(0, kv(foam.scaleXProperty(), 0, LIN), kv(foam.scaleYProperty(), 0, LIN)),
                    at(1800, kv(foam.scaleXProperty(), 0, LIN), kv(foam.scaleYProperty(), 0, LIN)),
                    at(1800 + period * 0.6, kv(foam.scaleXProperty(), 1.2, LIN), kv(foam.scaleYProperty(), 1.2, LIN)),
                    at(1800 + period, kv(foam.scaleXProperty(), 0, LIN), kv(foam.scaleYProperty(), 0, LIN)),
                    at(3400, kv(foam.scaleXProperty(), 0, LIN), kv(foam.scaleYProperty(), 0, LIN))));
        }
        an.add(tl(at(0, kv(top.rotateProperty(), 0)), at(300, kv(top.rotateProperty(), -28)),
                at(2700, kv(top.rotateProperty(), -28)), at(3000, kv(top.rotateProperty(), 0)),
                at(3400, kv(top.rotateProperty(), 0))));
        an.add(tl(at(0, kv(stream.opacityProperty(), 0, LIN)), at(400, kv(stream.opacityProperty(), 0, LIN)),
                at(401, kv(stream.opacityProperty(), 1, LIN)), at(2700, kv(stream.opacityProperty(), 1, LIN)),
                at(2701, kv(stream.opacityProperty(), 0, LIN)), at(3400, kv(stream.opacityProperty(), 0, LIN))));
        an.add(tl(at(0, kv(tea.yProperty(), 84), kv(tea.heightProperty(), 0)),
                at(300, kv(tea.yProperty(), 84), kv(tea.heightProperty(), 0)),
                at(2600, kv(tea.yProperty(), 66), kv(tea.heightProperty(), 18)),
                at(3400, kv(tea.yProperty(), 66), kv(tea.heightProperty(), 18))));
        return new Act("A high pour for foamy teh tarik", st, an);
    }

    // ---------------------------------------------------------------- 14. roti canai stretching

    private static Act rotiStretch() {
        Pane st = newStage();
        addCook(st);
        Rectangle table = rect(86, 74, 70, 4, 2, "#b08b5a");
        Ellipse dough = outline(ell(116, 70, 12, 12, "#f1dcae"), "#d4b87a");
        st.getChildren().addAll(table, armTo(st, 100, 66), dough);
        Timeline t = tl(
                at(0, kv(dough.scaleXProperty(), 0.6), kv(dough.scaleYProperty(), 1), kv(dough.translateYProperty(), 0)),
                at(400, kv(dough.translateYProperty(), -16, Interpolator.EASE_OUT), kv(dough.scaleXProperty(), 1.0)),
                at(800, kv(dough.translateYProperty(), 0, Interpolator.EASE_IN), kv(dough.scaleXProperty(), 1.9),
                        kv(dough.scaleYProperty(), 0.45)),
                at(1200, kv(dough.translateYProperty(), -14, Interpolator.EASE_OUT), kv(dough.scaleXProperty(), 2.4),
                        kv(dough.scaleYProperty(), 0.32)),
                at(1600, kv(dough.translateYProperty(), 0, Interpolator.EASE_IN), kv(dough.scaleXProperty(), 2.6),
                        kv(dough.scaleYProperty(), 0.25)),
                at(2000, kv(dough.scaleXProperty(), 1.3), kv(dough.scaleYProperty(), 0.5)),
                at(2400, kv(dough.scaleXProperty(), 1.3), kv(dough.scaleYProperty(), 0.9)),
                at(2800, kv(dough.scaleXProperty(), 0.6), kv(dough.scaleYProperty(), 1)));
        return new Act("Stretching roti canai dough thin", st, List.of(t));
    }

    // ---------------------------------------------------------------- 15. nasi lemak

    private static Act nasiLemak() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Ellipse leaf = ell(118, 76, 38, 10, "#3f9b4a");
        Ellipse rice = outline(ell(110, 68, 13, 9, "#ffffff"), "#e6e0d6");
        Group egg = new Group(outline(ell(0, 0, 8, 5, "#ffffff"), "#e6e0d6"), circ(0, -0.5, 2.6, "#f6b21a"));
        egg.setLayoutX(128);
        egg.setLayoutY(66);
        Ellipse sambal = ell(120, 71, 7, 4, "#c1272d");
        st.getChildren().addAll(leaf, armTo(st, 96, 58), rice, egg, sambal);
        an.add(appear(rice, 300, 450, -40, 3800));
        an.add(appear(egg, 1100, 400, -40, 3800));
        double[][] cuke = {{100, 74}, {106, 77}, {98, 79}};
        for (int i = 0; i < cuke.length; i++) {
            Circle slice = outline(circ(cuke[i][0], cuke[i][1], 3.4, "#b9e08a"), "#8cc05a");
            st.getChildren().add(slice);
            an.add(appear(slice, 1700 + i * 150, 350, -36, 3800));
        }
        an.add(appear(sambal, 2300, 350, -36, 3800));
        return new Act("Plating nasi lemak", st, an);
    }

    // ---------------------------------------------------------------- 16. nasi lemak ayam goreng

    private static Act ayamGoreng() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Ellipse plate = outline(ell(118, 78, 36, 8, "#ffffff"), "#cdbba6");
        Ellipse rice = outline(ell(106, 70, 12, 8, "#ffffff"), "#e6e0d6");
        Group chicken = new Group(outline(ell(0, 0, 9, 6.5, "#c98a3e"), "#8d5a22"),
                outline(new Line(7, -2, 13, -5), "#f5efe6"), circ(14, -5.5, 2, "#f5efe6"));
        chicken.setLayoutX(130);
        chicken.setLayoutY(68);
        st.getChildren().addAll(plate, rice, armTo(st, 100, 60));
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(200 + i * 35);
            Line spark = outline(new Line(130 + Math.cos(a) * 11, 74 + Math.sin(a) * 8,
                    130 + Math.cos(a) * 17, 74 + Math.sin(a) * 13), "#c98a3e");
            spark.setStrokeWidth(1.6);
            spark.setOpacity(0);
            st.getChildren().add(spark);
            an.add(tl(at(0, kv(spark.opacityProperty(), 0, LIN)), at(500, kv(spark.opacityProperty(), 0, LIN)),
                    at(501, kv(spark.opacityProperty(), 1, LIN)), at(800, kv(spark.opacityProperty(), 0, LIN)),
                    at(2600, kv(spark.opacityProperty(), 0, LIN))));
        }
        st.getChildren().add(chicken);
        an.add(tl(at(0, kv(chicken.translateYProperty(), -50, LIN), kv(chicken.opacityProperty(), 0, LIN)),
                at(100, kv(chicken.opacityProperty(), 1, LIN)),
                at(500, kv(chicken.translateYProperty(), 0, Interpolator.EASE_IN)),
                at(650, kv(chicken.translateYProperty(), -9, Interpolator.EASE_OUT)),
                at(800, kv(chicken.translateYProperty(), 0, Interpolator.EASE_IN)),
                at(2600, kv(chicken.translateYProperty(), 0, LIN))));
        return new Act("Dropping crispy ayam goreng on the rice", st, an);
    }

    // ---------------------------------------------------------------- 17/18. wok scenes

    private static Act meeGoreng() {
        return wok("Tossing mee goreng mamak in the wok",
                new String[] {"#f0b94a", "#f0b94a", "#e8493b", "#7cc04a", "#f0b94a", "#f5d08a"}, 5, 2.2, 1.0);
    }

    private static Act charKueyTeow() {
        return wok("Big flip for char kuey teow",
                new String[] {"#f4e8c8", "#ff9aa8", "#f4e8c8", "#e8f3d0", "#ff9aa8", "#f4e8c8"}, 5, 2.4, 1.3);
    }

    private static Act wok(String caption, String[] colors, double rx, double ry, double power) {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        flames(st, an, 96, 4);
        Arc bowl = new Arc(116, 58, 26, 17, 180, 180);
        bowl.setType(ArcType.CHORD);
        bowl.setFill(Color.web("#3d3d42"));
        Rectangle handle = rect(64, 55, 26, 4, 2, "#7a5538");
        Group wok = new Group(handle, bowl, brandText(116, 66, 30, "#ffffff"));
        st.getChildren().addAll(wok, armTo(st, 66, 58));
        for (int i = 0; i < colors.length; i++) {
            Ellipse food = ell(100 + i * 6.2, 56 - (i % 2) * 2, rx, ry, colors[i]);
            st.getChildren().add(food);
            double s = 200 + i * 60;
            double height = (26 + (i % 3) * 7) * power;
            an.add(tl(at(0, kv(food.translateYProperty(), 0), kv(food.rotateProperty(), 0, LIN)),
                    at(s, kv(food.translateYProperty(), 0), kv(food.rotateProperty(), 0, LIN)),
                    at(s + 380, kv(food.translateYProperty(), -height, Interpolator.EASE_OUT),
                            kv(food.rotateProperty(), 200 + i * 40, LIN)),
                    at(s + 760, kv(food.translateYProperty(), 0, Interpolator.EASE_IN),
                            kv(food.rotateProperty(), 360, LIN)),
                    at(1500, kv(food.translateYProperty(), 0), kv(food.rotateProperty(), 360, LIN))));
        }
        an.add(tl(at(0, kv(wok.translateYProperty(), 0), kv(wok.rotateProperty(), 0)),
                at(200, kv(wok.translateYProperty(), 3)),
                at(380, kv(wok.translateYProperty(), -6), kv(wok.rotateProperty(), -10)),
                at(760, kv(wok.translateYProperty(), 0), kv(wok.rotateProperty(), 0)),
                at(1500, kv(wok.translateYProperty(), 0), kv(wok.rotateProperty(), 0))));
        return new Act(caption, st, an);
    }

    // ---------------------------------------------------------------- 19. half-boiled eggs

    private static Act halfBoiledEggs() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle pot = rect(74, 58, 36, 24, 6, "#8b8f96");
        Ellipse water = ell(92, 58, 16, 3, "#cfe6ee");
        Ellipse e1 = outline(ell(85, 55, 6, 8, "#fff4e0"), "#d9c3a0");
        Ellipse e2 = outline(ell(99, 55, 6, 8, "#fff4e0"), "#d9c3a0");
        Circle clock = outline(circ(130, 20, 11, "#ffffff"), "#cdbba6");
        Line hand = outline(new Line(130, 20, 130, 12), "#c1272d");
        hand.setStrokeWidth(1.8);
        Rotate turn = new Rotate(0, 130, 20);
        hand.getTransforms().add(turn);
        Rectangle cup = outline(rect(126, 62, 24, 22, 5, "#fffaf2"), "#bbb2a8");
        Ellipse cupWhite = ell(138, 67, 9, 3.4, "#ffffff");
        Circle yolk = circ(138, 66, 4, "#f6b21a");
        Circle soy = circ(138, 36, 2, "#3a2210");
        Ellipse splash = ell(138, 66, 3, 1.2, "#3a2210");
        splash.setFill(Color.TRANSPARENT);
        splash.setStroke(Color.web("#3a2210"));
        st.getChildren().addAll(e1, e2, pot, water, brandText(92, 76, 28, "#ffffff"), armTo(st, 74, 56), clock, hand, cup, cupWhite, yolk, splash, soy);
        bubbles(st, an, 80, 106, 60, 4);
        for (Ellipse egg : new Ellipse[] {e1, e2}) {
            Timeline bob = tl(at(0, kv(egg.translateYProperty(), 0)),
                    at(egg == e1 ? 450 : 600, kv(egg.translateYProperty(), -4)));
            bob.setAutoReverse(true);
            an.add(bob);
        }
        Timeline wobble = tl(at(0, kv(yolk.scaleYProperty(), 1)), at(500, kv(yolk.scaleYProperty(), 0.8)));
        wobble.setAutoReverse(true);
        an.add(wobble);
        an.add(tl(at(0, kv(turn.angleProperty(), 0, LIN)), at(3000, kv(turn.angleProperty(), 360, LIN))));
        an.add(fall(soy, 1600, 500, 28, 3000));
        an.add(tl(at(0, kv(splash.opacityProperty(), 0, LIN), kv(splash.scaleXProperty(), 0.4)),
                at(2100, kv(splash.opacityProperty(), 0, LIN), kv(splash.scaleXProperty(), 0.4)),
                at(2101, kv(splash.opacityProperty(), 1, LIN)),
                at(2700, kv(splash.scaleXProperty(), 2.4), kv(splash.opacityProperty(), 0, LIN)),
                at(3000, kv(splash.opacityProperty(), 0, LIN))));
        return new Act("Timing the half-boiled eggs", st, an);
    }

    // ---------------------------------------------------------------- 20. kaya toast

    private static Act kayaToast() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle toast = outline(rect(94, 46, 16, 18, 4, "#e5b46a"), "#c28a3e");
        Rectangle toaster = outline(rect(86, 58, 32, 24, 6, "#b8bec6"), "#9aa0a8");
        Rectangle slot = rect(92, 58, 20, 3, 1, "#4a4f56");
        Ellipse plate = outline(ell(140, 80, 22, 4, "#ffffff"), "#cdbba6");
        Rectangle slice = rect(128, 70, 24, 6, 3, "#e5b46a");
        Rectangle kaya = rect(128, 68, 0, 4, 2, "#6fa03a");
        Group knife = new Group(outline(new Line(0, 0, 16, -9), "#b9bec4"));
        ((Line) knife.getChildren().get(0)).setStrokeWidth(3);
        knife.setLayoutX(124);
        knife.setLayoutY(68);
        st.getChildren().addAll(toast, toaster, slot, plate, slice, kaya, armTo(st, 128, 62), knife);
        an.add(tl(at(0, kv(toast.translateYProperty(), 16)), at(500, kv(toast.translateYProperty(), 16)),
                at(900, kv(toast.translateYProperty(), -4, Interpolator.EASE_OUT)),
                at(1100, kv(toast.translateYProperty(), 0)), at(3600, kv(toast.translateYProperty(), 0))));
        an.add(tl(at(0, kv(kaya.widthProperty(), 0), kv(knife.translateXProperty(), 0),
                        kv(knife.opacityProperty(), 0, LIN)),
                at(1500, kv(kaya.widthProperty(), 0), kv(knife.translateXProperty(), 0),
                        kv(knife.opacityProperty(), 0, LIN)),
                at(1501, kv(knife.opacityProperty(), 1, LIN)),
                at(2700, kv(kaya.widthProperty(), 24), kv(knife.translateXProperty(), 24)),
                at(3600, kv(kaya.widthProperty(), 24), kv(knife.translateXProperty(), 24))));
        return new Act("Spreading kaya on toast", st, an);
    }

    // ---------------------------------------------------------------- 21. steamed kaya butter bread

    private static Act steamedBread() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle tier1 = outline(rect(78, 66, 34, 12, 3, "#d9b36c"), "#b18a45");
        Rectangle tier2 = outline(rect(78, 56, 34, 12, 3, "#d9b36c"), "#b18a45");
        Polygon lidCone = outline(new Polygon(78, 56, 112, 56, 95, 44), "#b18a45");
        lidCone.setFill(Color.web("#e4c27f"));
        Group lid = new Group(lidCone, circ(95, 43, 2.5, "#b18a45"));
        Ellipse plate = outline(ell(138, 80, 20, 4, "#ffffff"), "#cdbba6");
        Ellipse bun = outline(ell(138, 70, 15, 10, "#f6ead0"), "#e0cfa8");
        Rectangle butter = rect(133, 59, 10, 6, 2, "#ffe27a");
        Circle drip = circ(144, 68, 1.8, "#ffe27a");
        st.getChildren().addAll(tier1, tier2, lid, plate, bun, butter, drip, armTo(st, 80, 54));
        for (int i = 0; i < 5; i++) {
            Circle puff = circ(86 + i * 5, 54, 3 + (i % 3), "#e9edf1");
            puff.setOpacity(0);
            st.getChildren().add(puff);
            double period = 1300 + i * 150;
            an.add(tl(at(0, kv(puff.translateYProperty(), 0, LIN), kv(puff.translateXProperty(), 0, LIN),
                            kv(puff.opacityProperty(), 0.8, LIN)),
                    at(period, kv(puff.translateYProperty(), -26, LIN),
                            kv(puff.translateXProperty(), i % 2 == 0 ? 6 : -6, LIN),
                            kv(puff.opacityProperty(), 0, LIN))));
        }
        an.add(tl(at(0, kv(lid.translateYProperty(), 0), kv(lid.rotateProperty(), 0)),
                at(900, kv(lid.translateYProperty(), 0), kv(lid.rotateProperty(), 0)),
                at(1300, kv(lid.translateYProperty(), -14), kv(lid.rotateProperty(), 10)),
                at(2600, kv(lid.translateYProperty(), -14), kv(lid.rotateProperty(), 10)),
                at(3000, kv(lid.translateYProperty(), 0), kv(lid.rotateProperty(), 0)),
                at(3600, kv(lid.translateYProperty(), 0), kv(lid.rotateProperty(), 0))));
        an.add(tl(at(0, kv(butter.scaleXProperty(), 1), kv(butter.scaleYProperty(), 1),
                        kv(butter.translateYProperty(), 0), kv(butter.opacityProperty(), 1, LIN)),
                at(1200, kv(butter.scaleXProperty(), 1), kv(butter.scaleYProperty(), 1)),
                at(3000, kv(butter.scaleXProperty(), 1.7), kv(butter.scaleYProperty(), 0.3),
                        kv(butter.translateYProperty(), 4), kv(butter.opacityProperty(), 0.8, LIN)),
                at(3600, kv(butter.scaleXProperty(), 1.7), kv(butter.scaleYProperty(), 0.3))));
        an.add(tl(at(0, kv(drip.opacityProperty(), 0, LIN), kv(drip.translateYProperty(), 0, LIN)),
                at(2300, kv(drip.opacityProperty(), 0, LIN)),
                at(2301, kv(drip.opacityProperty(), 1, LIN)),
                at(3200, kv(drip.translateYProperty(), 8, LIN), kv(drip.opacityProperty(), 0, LIN)),
                at(3600, kv(drip.opacityProperty(), 0, LIN))));
        return new Act("Lifting the lid on steamed kaya butter bread", st, an);
    }

    // ---------------------------------------------------------------- 22. curry puff

    private static Act curryPuff() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle oil = rect(96, 76, 56, 10, 4, "#e29a2b");
        oil.setOpacity(0.85);
        Ellipse pastry = outline(ell(0, 0, 16, 11, "#e9c98a"), "#c9a05a");
        Ellipse golden = ell(0, 0, 16, 11, "#c47a22");
        golden.setOpacity(0);
        Circle filling = circ(0, 0, 6, "#e08a2e");
        filling.setOpacity(0);
        Group crimps = new Group();
        double[][] marks = {{9, -5, 12, -3}, {10, 0, 13, 0}, {9, 5, 12, 3}};
        for (double[] m : marks) {
            Line crimp = outline(new Line(m[0], m[1], m[2], m[3]), "#b88a4a");
            crimp.setStrokeWidth(1.6);
            crimps.getChildren().add(crimp);
        }
        crimps.setOpacity(0);
        Group puff = new Group(pastry, golden, filling, crimps);
        puff.setLayoutX(120);
        puff.setLayoutY(54);
        st.getChildren().addAll(oil, armTo(st, 100, 56), puff);
        bubbles(st, an, 104, 142, 76, 4);
        an.add(tl(
                at(0, kv(pastry.scaleXProperty(), 1), kv(golden.scaleXProperty(), 1),
                        kv(filling.opacityProperty(), 0, LIN), kv(crimps.opacityProperty(), 0, LIN),
                        kv(puff.translateYProperty(), 0), kv(golden.opacityProperty(), 0, LIN)),
                at(500, kv(filling.opacityProperty(), 1, LIN)),
                at(1200, kv(filling.opacityProperty(), 1, LIN)),
                at(1400, kv(filling.opacityProperty(), 0, LIN), kv(pastry.scaleXProperty(), 0.62),
                        kv(golden.scaleXProperty(), 0.62)),
                at(1600, kv(crimps.opacityProperty(), 1, LIN)),
                at(2000, kv(puff.translateYProperty(), 0)),
                at(2500, kv(puff.translateYProperty(), 20, Interpolator.EASE_IN)),
                at(3300, kv(golden.opacityProperty(), 0.9, LIN)),
                at(3800, kv(puff.translateYProperty(), 20), kv(golden.opacityProperty(), 0.9, LIN))));
        return new Act("Filling, crimping and frying a curry puff", st, an);
    }

    // ---------------------------------------------------------------- 23. kuih lapis

    private static Act kuihLapis() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Ellipse plate = outline(ell(120, 86, 30, 4, "#ffffff"), "#cdbba6");
        st.getChildren().addAll(plate, armTo(st, 118, 8));
        for (int i = 0; i < 6; i++) {
            Rectangle layer = rect(98, 78 - i * 6, 44, 6, 2, i % 2 == 0 ? "#f48fb1" : "#fff3e0");
            layer.setStroke(Color.web("#e6c9b4"));
            st.getChildren().add(layer);
            an.add(appear(layer, i * 350, 260, -34, 4200));
        }
        Line cut = outline(new Line(120, 48, 120, 84), "#5a3d2b");
        cut.setOpacity(0);
        Rectangle blade = rect(0, 0, 3, 28, 1, "#b9bec4");
        Rectangle grip = rect(-1, -8, 5, 9, 2, "#7a5538");
        Group knife = new Group(blade, grip);
        knife.setLayoutX(119);
        knife.setLayoutY(14);
        knife.setOpacity(0);
        st.getChildren().addAll(cut, knife);
        an.add(tl(at(0, kv(knife.translateYProperty(), -30, LIN), kv(knife.opacityProperty(), 0, LIN),
                        kv(cut.opacityProperty(), 0, LIN)),
                at(2500, kv(knife.translateYProperty(), -30, LIN), kv(knife.opacityProperty(), 0, LIN)),
                at(2501, kv(knife.opacityProperty(), 1, LIN)),
                at(2900, kv(knife.translateYProperty(), 28, Interpolator.EASE_IN)),
                at(2901, kv(cut.opacityProperty(), 0.7, LIN)),
                at(3300, kv(knife.translateYProperty(), -30, Interpolator.EASE_OUT)),
                at(3400, kv(knife.opacityProperty(), 0, LIN)),
                at(4200, kv(knife.opacityProperty(), 0, LIN), kv(cut.opacityProperty(), 0.7, LIN))));
        return new Act("Stacking and cutting kuih lapis", st, an);
    }

    // ---------------------------------------------------------------- 24. pisang goreng

    private static Act pisangGoreng() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Ellipse bowl = outline(ell(104, 78, 22, 8, "#d8d2c6"), "#cdbba6");
        Ellipse batter = ell(104, 75, 17, 4.5, "#f1e2b8");
        Rectangle pan = rect(132, 74, 36, 12, 5, "#4a4a4f");
        Rectangle oil = rect(134, 74, 32, 3, 1, "#d98a1f");
        Ellipse fruit = outline(ell(0, 0, 14, 4.6, "#f4d03f"), "#c9a31a");
        Ellipse coat = ell(0, 0, 14, 4.6, "#e6c98a");
        Ellipse gold = ell(0, 0, 14, 4.6, "#c47a22");
        coat.setOpacity(0);
        gold.setOpacity(0);
        Group banana = new Group(fruit, coat, gold);
        banana.setRotate(28);
        banana.setLayoutX(104);
        banana.setLayoutY(34);
        Line arm = armTo(st, 96, 38);
        arm.endXProperty().bind(banana.translateXProperty().add(96));
        arm.endYProperty().bind(banana.translateYProperty().add(38));
        st.getChildren().addAll(bowl, batter, pan, oil, arm, banana);
        bubbles(st, an, 138, 162, 74, 3);
        an.add(tl(
                at(0, kv(banana.translateXProperty(), 0), kv(banana.translateYProperty(), 0),
                        kv(coat.opacityProperty(), 0, LIN), kv(gold.opacityProperty(), 0, LIN)),
                at(400, kv(banana.translateYProperty(), 0)),
                at(900, kv(banana.translateYProperty(), 34, Interpolator.EASE_IN)),
                at(1300, kv(banana.translateYProperty(), 0, Interpolator.EASE_OUT), kv(coat.opacityProperty(), 1, LIN)),
                at(1900, kv(banana.translateXProperty(), 46), kv(banana.translateYProperty(), -4)),
                at(2400, kv(banana.translateXProperty(), 46), kv(banana.translateYProperty(), 36, Interpolator.EASE_IN)),
                at(3300, kv(gold.opacityProperty(), 0.9, LIN)),
                at(3700, kv(banana.translateXProperty(), 46), kv(banana.translateYProperty(), -4)),
                at(4200, kv(banana.translateXProperty(), 0), kv(banana.translateYProperty(), 0),
                        kv(coat.opacityProperty(), 1, LIN), kv(gold.opacityProperty(), 0.9, LIN))));
        return new Act("Dipping and frying pisang goreng", st, an);
    }

    // ---------------------------------------------------------------- 25. service bell

    private static Act serviceBell() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle base = rect(98, 76, 40, 5, 2, "#9a7b3a");
        Arc dome = new Arc(118, 76, 19, 19, 0, 180);
        dome.setType(ArcType.CHORD);
        dome.setFill(Color.web("#d4af37"));
        dome.setStroke(Color.web("#b8932a"));
        Circle knob = circ(118, 56, 3, "#b8932a");
        Circle hand = new Circle(118, 38, 6, SKIN);
        Line arm = armTo(st, 112, 40);
        arm.endYProperty().bind(hand.translateYProperty().add(40));
        Text ding = new Text(128, 28, "ding!");
        ding.setFont(Font.font("System", FontWeight.BOLD, 13));
        ding.setFill(Color.web("#b8932a"));
        ding.setOpacity(0);
        st.getChildren().addAll(base, dome, knob);
        for (int i = 0; i < 2; i++) {
            Circle ripple = new Circle(118, 66, 12, Color.TRANSPARENT);
            ripple.setStroke(Color.web("#d4af37"));
            ripple.setStrokeWidth(2);
            ripple.setOpacity(0);
            st.getChildren().add(ripple);
            double delay = i * 250;
            an.add(tl(at(0, kv(ripple.scaleXProperty(), 1), kv(ripple.scaleYProperty(), 1),
                            kv(ripple.opacityProperty(), 0, LIN)),
                    at(450 + delay, kv(ripple.opacityProperty(), 0, LIN)),
                    at(451 + delay, kv(ripple.opacityProperty(), 0.9, LIN)),
                    at(1200 + delay, kv(ripple.scaleXProperty(), 2.6), kv(ripple.scaleYProperty(), 2.6),
                            kv(ripple.opacityProperty(), 0, LIN)),
                    at(2400, kv(ripple.opacityProperty(), 0, LIN))));
        }
        st.getChildren().addAll(arm, hand, ding);
        an.add(tl(at(0, kv(hand.translateYProperty(), 0)), at(300, kv(hand.translateYProperty(), 0)),
                at(450, kv(hand.translateYProperty(), 12, Interpolator.EASE_IN)),
                at(600, kv(hand.translateYProperty(), 0, Interpolator.EASE_OUT)),
                at(2400, kv(hand.translateYProperty(), 0))));
        an.add(tl(at(0, kv(ding.opacityProperty(), 0, LIN), kv(ding.translateYProperty(), 0, LIN)),
                at(500, kv(ding.opacityProperty(), 0, LIN)),
                at(501, kv(ding.opacityProperty(), 1, LIN)),
                at(1100, kv(ding.translateYProperty(), -6, LIN)),
                at(1400, kv(ding.opacityProperty(), 0, LIN)),
                at(2400, kv(ding.opacityProperty(), 0, LIN))));
        return new Act("Ringing the order bell", st, an);
    }

    // ---------------------------------------------------------------- 26. order ready tray

    private static Act readyTray() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        Rectangle slip = outline(rect(124, 52, 10, 14, 1, "#fffdf5"), "#cdbba6");
        Group tray = new Group(
                rect(80, 66, 62, 5, 3, "#8f959c"),
                outline(rect(88, 52, 12, 14, 3, "#fffaf2"), "#bbb2a8"),
                outline(ell(114, 65, 13, 3, "#ffffff"), "#cdbba6"),
                slip,
                outline(new Line(126, 56, 132, 56), "#cdbba6"),
                outline(new Line(126, 60, 132, 60), "#cdbba6"));
        Path check = new Path(new MoveTo(147, 36), new LineTo(151, 40), new LineTo(158, 31));
        check.setStroke(Color.WHITE);
        check.setStrokeWidth(2.6);
        check.setStrokeLineCap(StrokeLineCap.ROUND);
        check.setFill(Color.TRANSPARENT);
        check.getStrokeDashArray().setAll(18.0, 18.0);
        Group tick = new Group(circ(152, 36, 11, "#3cb371"), check);
        tick.setScaleX(0);
        tick.setScaleY(0);
        st.getChildren().addAll(armTo(st, 78, 68), tray, tick);
        an.add(tl(at(0, kv(tray.translateXProperty(), -60), kv(tray.opacityProperty(), 0, LIN)),
                at(50, kv(tray.opacityProperty(), 1, LIN)),
                at(800, kv(tray.translateXProperty(), 0, Interpolator.EASE_OUT)),
                at(3400, kv(tray.translateXProperty(), 0))));
        an.add(tl(at(0, kv(tick.scaleXProperty(), 0), kv(tick.scaleYProperty(), 0),
                        kv(check.strokeDashOffsetProperty(), 18, LIN)),
                at(1000, kv(tick.scaleXProperty(), 0), kv(tick.scaleYProperty(), 0)),
                at(1300, kv(tick.scaleXProperty(), 1.2, Interpolator.EASE_OUT),
                        kv(tick.scaleYProperty(), 1.2, Interpolator.EASE_OUT),
                        kv(check.strokeDashOffsetProperty(), 18, LIN)),
                at(1450, kv(tick.scaleXProperty(), 1), kv(tick.scaleYProperty(), 1)),
                at(1800, kv(check.strokeDashOffsetProperty(), 0, LIN)),
                at(3400, kv(tick.scaleXProperty(), 1), kv(tick.scaleYProperty(), 1),
                        kv(check.strokeDashOffsetProperty(), 0, LIN))));
        return new Act("Order up! Tray is ready", st, an);
    }

    // ---------------------------------------------------------------- 27. steaming milk

    private static Act steamMilk() {
        Pane st = newStage();
        addCook(st);
        List<Animation> an = new ArrayList<>();
        // Steel pitcher with a handle, seen slightly from above.
        Polygon body = new Polygon(104, 46, 160, 46, 154, 86, 110, 86);
        body.setFill(new javafx.scene.paint.LinearGradient(0, 0, 1, 0, true,
                javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, Color.web("#8e979f")),
                new javafx.scene.paint.Stop(0.25, Color.web("#f3f6f9")),
                new javafx.scene.paint.Stop(0.55, Color.web("#c3cad1")),
                new javafx.scene.paint.Stop(1, Color.web("#7f8890"))));
        body.setStroke(Color.web("#6f7880"));
        Rectangle shine = rect(114, 52, 4, 30, 3, "#ffffff");
        shine.setOpacity(0.7);
        Arc handle = new Arc(160, 62, 9, 11, -90, 180);
        handle.setType(ArcType.OPEN);
        handle.setFill(Color.TRANSPARENT);
        handle.setStroke(Color.web("#9aa3ab"));
        handle.setStrokeWidth(3);
        Ellipse rim = ell(132, 46, 28, 7, "#eef1f4");
        rim.setStroke(LINE);
        Ellipse milk = ell(132, 46, 24, 5, "#ffffff");
        milk.setFill(new javafx.scene.paint.RadialGradient(0, 0, 0.5, 0.5, 0.8, true,
                javafx.scene.paint.CycleMethod.NO_CYCLE,
                new javafx.scene.paint.Stop(0, Color.web("#ffffff")),
                new javafx.scene.paint.Stop(1, Color.web("#ece6dc"))));
        st.getChildren().addAll(handle, body, shine, rim, milk, brandText(132, 74, 34, "#4a5560"));
        // Swirl rings spinning around the wand.
        for (int i = 0; i < 3; i++) {
            Ellipse ring = ell(134, 46, 6 + i * 6, 1.8 + i * 0.9, "#ffffff");
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(Color.web("#e3e8ee"));
            ring.setStrokeWidth(1.3);
            st.getChildren().add(ring);
            an.add(tl(at(0, kv(ring.scaleXProperty(), 0.6, LIN), kv(ring.opacityProperty(), 0.9, LIN)),
                    at(900 + i * 150, kv(ring.scaleXProperty(), 1.15, LIN), kv(ring.opacityProperty(), 0, LIN))));
        }
        // Steam wand dipping into the milk.
        Group wand = new Group(outline(new Line(0, 0, -6, 40), "#b9bec4"), circ(0, 0, 3.5, "#333333"));
        wand.setLayoutX(138);
        wand.setLayoutY(8);
        ((Line) wand.getChildren().get(0)).setStrokeWidth(3.5);
        Rotate sway = new Rotate(0, 0, 0);
        wand.getTransforms().add(sway);
        st.getChildren().add(wand);
        an.add(tl(at(0, kv(sway.angleProperty(), -3)), at(450, kv(sway.angleProperty(), 3))));
        ((Timeline) an.get(an.size() - 1)).setAutoReverse(true);
        // Foam bubbles on the milk that grow and pop.
        for (int i = 0; i < 6; i++) {
            Circle bubble = outline(circ(118 + i * 6.5, 45 + (i % 2) * 2, 1.8 + (i % 3) * 0.5, "#ffffff"), "#d9dfe6");
            bubble.setScaleX(0);
            bubble.setScaleY(0);
            st.getChildren().add(bubble);
            double period = 800 + i * 110;
            an.add(tl(at(0, kv(bubble.scaleXProperty(), 0, LIN), kv(bubble.scaleYProperty(), 0, LIN)),
                    at(period * 0.7, kv(bubble.scaleXProperty(), 1.3, LIN), kv(bubble.scaleYProperty(), 1.3, LIN)),
                    at(period, kv(bubble.scaleXProperty(), 0, LIN), kv(bubble.scaleYProperty(), 0, LIN))));
        }
        // Steam puffs rising from the pitcher.
        for (int i = 0; i < 3; i++) {
            Circle puff = circ(124 + i * 10, 38, 3.5, "#e9edf1");
            puff.setOpacity(0);
            st.getChildren().add(puff);
            double period = 1300 + i * 200;
            an.add(tl(at(0, kv(puff.translateYProperty(), 0, LIN), kv(puff.opacityProperty(), 0.8, LIN)),
                    at(period, kv(puff.translateYProperty(), -22, LIN), kv(puff.opacityProperty(), 0, LIN))));
        }
        st.getChildren().add(armTo(st, 104, 54));
        return new Act("Steaming milk for the latte", st, an);
    }
}
