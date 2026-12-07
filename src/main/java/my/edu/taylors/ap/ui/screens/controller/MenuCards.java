// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.controller;

import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.util.Images;
import my.edu.taylors.ap.ui.screens.util.Money;

/** Builds the repeated menu nodes (dish cards and pick cards) from data. */
final class MenuCards {

    private MenuCards() {
    }

    /** Figma "dish" card (212 x 268): picture, name ★, allergens, price, 💬 and + buttons. */
    static VBox dishCard(MenuItem item, String allergenLine, List<String> conflicts,
                         Consumer<MenuItem> onAdd, Consumer<MenuItem> onAsk) {
        HBox pic = picture(item, 110, 92, "dish-pic");

        TextFlow name = new TextFlow();
        name.getStyleClass().add("dish-name");
        Text nameText = new Text(item.name());
        nameText.getStyleClass().add("dish-name-text");
        name.getChildren().add(nameText);
        if (item.popular()) {
            Text star = new Text(" ★");
            star.getStyleClass().add("dish-star");
            name.getChildren().add(star);
        }

        Label allergens = new Label(allergenLine);
        allergens.getStyleClass().add("dish-allergens");
        allergens.setWrapText(true);
        allergens.setMinHeight(Region.USE_PREF_SIZE);

        VBox info = new VBox(name, allergens);
        info.getStyleClass().add("dish-info");
        if (!conflicts.isEmpty()) {
            Label warn = new Label("⚠ Contains " + String.join(", ", conflicts));
            warn.getStyleClass().add("dish-warn");
            warn.setWrapText(true);
            warn.setMinHeight(Region.USE_PREF_SIZE);
            info.getChildren().add(warn);
        }
        info.getChildren().add(price(item, "price"));

        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);

        Button ask = new Button("💬");
        ask.getStyleClass().add("dish-ask");
        ask.setMinWidth(Region.USE_PREF_SIZE);
        ask.setTooltip(new Tooltip("Ask LYS Kopi AI about " + item.name()));
        ask.setOnAction(e -> onAsk.accept(item));

        Button add = new Button("+");
        add.getStyleClass().add("dish-add");
        add.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(add, Priority.ALWAYS);
        add.setTooltip(new Tooltip("Add " + item.name() + " to your order"));
        add.setOnAction(e -> onAdd.accept(item));

        HBox actions = new HBox(ask, add);
        actions.getStyleClass().add("dish-act");
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(pic, info, push, actions);
        card.getStyleClass().add("dish");
        if (!conflicts.isEmpty()) {
            card.getStyleClass().add("dish-conflict");
        }
        return card;
    }

    /** Figma "pick" card (193 wide): picture, name, ✨ reason, price and round + button. */
    static VBox pickCard(MenuItem item, Consumer<MenuItem> onAdd) {
        HBox pic = picture(item, 86, 72, "pk-pic");

        Label name = new Label(item.name());
        name.getStyleClass().add("pk-name");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);

        Label why = new Label("✨ " + item.pickReason());
        why.getStyleClass().add("pk-why");
        why.setWrapText(true);
        why.setMinHeight(Region.USE_PREF_SIZE);

        Region push = new Region();
        HBox.setHgrow(push, Priority.ALWAYS);

        Button add = new Button("+");
        add.getStyleClass().add("pk-add");
        add.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        add.setTooltip(new Tooltip("Add " + item.name() + " to your order"));
        add.setOnAction(e -> onAdd.accept(item));

        HBox foot = new HBox(price(item, "price"), push, add);
        foot.getStyleClass().add("pk-foot");
        foot.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(name, why, foot);
        body.getStyleClass().add("pk-body");

        VBox card = new VBox(pic, body);
        card.getStyleClass().add("pick");
        return card;
    }

    /** Figma "KOPI AI SUGGESTS" row card (frame 5): picture, name ★, allergens, price, 💬, +. */
    static HBox suggestionCard(MenuItem item, String allergenLine, List<String> conflicts,
                               Consumer<MenuItem> onAdd, Consumer<MenuItem> onAsk) {
        HBox pic = picture(item, 62, 52, "sg-pic");
        pic.setMinWidth(Region.USE_PREF_SIZE);

        TextFlow name = new TextFlow();
        Text nameText = new Text(item.name());
        nameText.getStyleClass().add("sg-name-text");
        name.getChildren().add(nameText);
        if (item.popular()) {
            Text star = new Text(" ★");
            star.getStyleClass().add("dish-star");
            name.getChildren().add(star);
        }
        Label allergens = new Label(allergenLine);
        allergens.getStyleClass().add("sg-allergens");
        allergens.setWrapText(true);
        allergens.setMinHeight(Region.USE_PREF_SIZE);
        VBox info = new VBox(name, allergens);
        info.getStyleClass().add("sg-info");
        if (!conflicts.isEmpty()) {
            Label warn = new Label("⚠ Contains " + String.join(", ", conflicts));
            warn.getStyleClass().add("dish-warn");
            warn.setWrapText(true);
            warn.setMinHeight(Region.USE_PREF_SIZE);
            info.getChildren().add(warn);
        }
        info.getChildren().add(price(item, "price"));
        HBox.setHgrow(info, Priority.ALWAYS);

        Button ask = new Button("💬");
        ask.getStyleClass().add("sg-ask");
        ask.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        ask.setTooltip(new Tooltip("Ask LYS Kopi AI about " + item.name()));
        ask.setOnAction(e -> onAsk.accept(item));

        Button add = new Button("+");
        add.getStyleClass().add("sg-add");
        add.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        add.setTooltip(new Tooltip("Add " + item.name() + " to your order"));
        add.setOnAction(e -> onAdd.accept(item));

        HBox card = new HBox(pic, info, ask, add);
        card.getStyleClass().add("sg-card");
        card.setAlignment(Pos.CENTER_LEFT);
        return card;
    }

    /** "RM" small + "2.80" bold, as in Figma. */
    private static HBox price(MenuItem item, String styleClass) {
        Label currency = new Label("RM");
        currency.getStyleClass().add("price-currency");
        Label amount = new Label(Money.amount(item.priceSen()));
        amount.getStyleClass().add("price-amount");
        HBox box = new HBox(currency, amount);
        box.getStyleClass().add(styleClass);
        box.setAlignment(Pos.BASELINE_LEFT);
        return box;
    }

    private static HBox picture(MenuItem item, double w, double h, String styleClass) {
        Node image = Images.viewOrText(item.imageFile(), w, h, item.fallbackIcon(), "food-fallback");
        HBox box = new HBox(image);
        box.getStyleClass().add(styleClass);
        box.setAlignment(Pos.CENTER);
        return box;
    }
}
