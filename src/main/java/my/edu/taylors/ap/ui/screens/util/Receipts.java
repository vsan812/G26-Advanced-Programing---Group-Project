// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.OrderDraft;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.navigation.Route;
import my.edu.taylors.ap.ui.screens.navigation.SceneNavigator;
import my.edu.taylors.ap.ui.screens.state.AppState;

/** Opens the Receipt screen (frames 11–13) and builds the plain-text receipt used for printing. */
public final class Receipts {

    /** "7:30pm" as on the Figma ticket. */
    public static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private Receipts() {
    }

    /** Shows the Receipt screen for {@code sent}. */
    public static void open(SentOrder sent) {
        AppState.get().setReceiptOrderId(sent.id());
        SceneNavigator navigator = SceneNavigator.get();
        if (navigator.getCurrent() == Route.RECEIPT) {
            navigator.replace(Route.RECEIPT);
        } else {
            navigator.goTo(Route.RECEIPT);
        }
    }

    /** "7:30pm" */
    public static String time(SentOrder sent) {
        return TIME.format(sent.sentAt()).replace("AM", "am").replace("PM", "pm");
    }

    /** Text version for printing / copying. */
    public static String text(SentOrder sent) {
        OrderDraft order = sent.order();
        StringBuilder sb = new StringBuilder();
        sb.append("Lee Yi San Kopitiam\n")
                .append("Order ").append(sent.id()).append(" · ").append(order.whereLabel()).append('\n')
                .append(DATE_TIME.format(sent.sentAt())).append("\n\n");
        for (CartLine line : order.lines()) {
            sb.append(line.quantity()).append(" × ").append(line.item().name())
                    .append("  (").append(line.item().code()).append(" · ")
                    .append(Money.format(line.item().priceSen())).append(" each)");
            if (line.hasNote()) {
                sb.append("  – ").append(line.note());
            }
            sb.append("   ").append(Money.format(line.lineTotalSen())).append('\n');
        }
        sb.append('\n')
                .append("Subtotal   ").append(Money.format(order.price().subtotalSen())).append('\n')
                .append(serviceLabel(order)).append("   ").append(Money.format(order.price().serviceChargeSen())).append('\n')
                .append("Rounding (nearest 5 sen)   ").append(signed(order.price().roundingSen())).append('\n')
                .append("Total to pay   ").append(Money.format(order.price().totalSen())).append("\n\n")
                .append("Status: ").append(sent.statusLabel());
        if (!order.allergies().isEmpty()) {
            sb.append("\nKitchen was told about: ").append(String.join(", ", order.allergies()));
        }
        return sb.toString();
    }

    /** "Service charge (8%)" or "Service charge (takeaway)". */
    public static String serviceLabel(OrderDraft order) {
        return order.dineIn() ? "Service charge (" + Pricing.SERVICE_CHARGE_PERCENT + "%)" : "Service charge (takeaway)";
    }

    /** "+RM0.01" / "-RM0.02" as on the Figma receipt. */
    public static String signed(long sen) {
        return sen < 0 ? Money.format(sen) : "+" + Money.format(sen);
    }
}
