// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.util;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Small "Afternoon treat" box with a progress bar towards the K1 free Kaya Toast. */
public final class PromoBar {

    static final String QUILLMARK = "generated";

    private PromoBar() {
    }

    /** The box for this subtotal, or {@code null} when the afternoon treat is not running now. */
    public static Node build(long subtotalSen) {
        Pricing.Treat t = Pricing.treat(subtotalSen);
        if (!t.active()) {
            return null;
        }
        Label title = new Label(t.qualifies()
                ? "Afternoon treat: a FREE Kaya Toast is included!"
                : "Afternoon treat: spend " + Money.format(t.remainingSen()) + " more for a FREE Kaya Toast");
        title.setWrapText(true);
        title.setStyle("-fx-font-family: 'Fredoka Bold'; -fx-font-size: 13px; -fx-text-fill: #7a4a1e;");
        ProgressBar bar = new ProgressBar(t.percent() / 100.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(12);
        bar.setStyle("-fx-accent: " + (t.qualifies() ? "#3f9b5b" : "#c47a45") + ";");
        HBox.setHgrow(bar, Priority.ALWAYS);
        Label pct = new Label(t.percent() + "%");
        pct.setMinWidth(Label.USE_PREF_SIZE);
        pct.setStyle("-fx-font-family: 'Fredoka Bold'; -fx-font-size: 12px; -fx-text-fill: #7a4a1e;");
        HBox row = new HBox(8, bar, pct);
        row.setAlignment(Pos.CENTER_LEFT);
        Label sub = new Label("3 pm - 6 pm, orders from " + Money.format(t.thresholdSen()) + " (subtotal). One per order.");
        sub.setWrapText(true);
        sub.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #8a7766;");
        VBox box = new VBox(5, title, row, sub);
        box.setStyle("-fx-background-color: #fdf3e3; -fx-background-radius: 12; -fx-border-color: #f0d9b5;"
                + " -fx-border-radius: 12; -fx-padding: 9 12 9 12;");
        return box;
    }

    /** Promotions and house rules for customers (K1-K5), with "On now" for the ones active right now. */
    public static Node rulesCard(long cartSubtotalSen) {
        my.edu.taylors.ap.scenario.mine.MyKopitiamRules r = Pricing.houseRules();
        VBox card = new VBox(10);
        card.setStyle("-fx-background-color: #fffdf9; -fx-background-radius: 16; -fx-border-color: #f0d9b5;"
                + " -fx-border-radius: 16; -fx-padding: 14 16 14 16;");
        Label title = new Label("Promotions and house rules");
        title.setStyle("-fx-font-family: 'Fredoka Bold'; -fx-font-size: 16px; -fx-text-fill: #2e1d14;");
        card.getChildren().add(title);
        if (r == null) {
            card.getChildren().add(text("Promotions and house rules load from the menu data in the full app."));
            return card;
        }
        java.time.LocalDateTime now = Pricing.now();
        int minute = now.getHour() * 60 + now.getMinute();
        boolean weekday = now.getDayOfWeek().getValue() <= 5;

        // K1 afternoon treat
        boolean treatOn = minute >= my.edu.taylors.ap.scenario.mine.MyKopitiamRules.TREAT_START_MINUTE
                && minute < my.edu.taylors.ap.scenario.mine.MyKopitiamRules.TREAT_END_MINUTE;
        VBox treat = section("Afternoon treat", treatOn,
                "3 pm - 6 pm: orders with a subtotal of " + Money.format(r.freeToastThresholdSen())
                        + " or more get ONE free Kaya Toast. One per order.");
        Node bar = build(cartSubtotalSen);
        if (bar != null && cartSubtotalSen > 0) {
            treat.getChildren().add(bar);
        } else if (!treatOn) {
            treat.getChildren().add(text("Starts at 3 pm."));
        }
        card.getChildren().add(treat);

        // K2 rush-hour Teh Tarik limit
        boolean rushOn = weekday && minute < r.rushHourEndMinute();
        card.getChildren().add(section("Morning rush (Teh Tarik limit)", rushOn,
                "Mon - Fri before " + clock(r.rushHourEndMinute()) + ": at most " + r.rushHourTehTarikCap()
                        + " Teh Tarik per order, because one tea master pulls every cup by hand. Other drinks have no limit."));

        // K3 charges, K4 rounding, K5 allergens
        card.getChildren().add(section("Charges", false,
                "Dine in: " + r.serviceChargePercent() + "% service charge on the subtotal. Takeaway: "
                        + Money.format(my.edu.taylors.ap.scenario.mine.MyKopitiamRules.CONTAINER_FEE_SEN)
                        + " per drink for the container instead."));
        card.getChildren().add(section("Rounding", false, "The total is rounded to the nearest 5 sen."));
        card.getChildren().add(section("Allergies", false,
                "Our allergen list may be incomplete, so we never say a dish is allergen-free. "
                        + "Please tell our staff about any allergy before you eat."));
        return card;
    }

    private static VBox section(String name, boolean onNow, String body) {
        Label head = new Label(name);
        head.setStyle("-fx-font-family: 'Fredoka Bold'; -fx-font-size: 14px; -fx-text-fill: #4a3122;");
        HBox top = new HBox(8, head);
        top.setAlignment(Pos.CENTER_LEFT);
        if (onNow) {
            Label on = new Label("On now");
            on.setStyle("-fx-background-color: #dff1e3; -fx-background-radius: 10; -fx-padding: 1 8 1 8;"
                    + " -fx-font-family: 'Fredoka Bold'; -fx-font-size: 11.5px; -fx-text-fill: #2f7a45;");
            top.getChildren().add(on);
        }
        return new VBox(3, top, text(body));
    }

    private static Label text(String body) {
        Label l = new Label(body);
        l.setWrapText(true);
        l.setMinHeight(Label.USE_PREF_SIZE);
        l.setStyle("-fx-font-size: 13px; -fx-text-fill: #5d4d41;");
        return l;
    }

    /** 525 -> "8:45 am" */
    private static String clock(int minuteOfDay) {
        int h = minuteOfDay / 60;
        int m = minuteOfDay % 60;
        return (h % 12 == 0 ? 12 : h % 12) + ":" + String.format("%02d", m) + (h < 12 ? " am" : " pm");
    }

    /** One sentence for the chat when the order is sent, or "" when the treat is not running. */
    public static String sentNote(long subtotalSen) {
        Pricing.Treat t = Pricing.treat(subtotalSen);
        if (!t.active()) {
            return "";
        }
        if (t.qualifies()) {
            return " Your **free Kaya Toast** (afternoon treat) is included.";
        }
        return " Heads up: the afternoon treat is on now. You were **" + Money.format(t.remainingSen())
                + "** away from a free Kaya Toast (" + t.percent() + "% there). Your order is sent anyway.";
    }
}
