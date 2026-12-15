// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.time.Instant;
import java.util.List;

/**
 * A collected bill (frame 19, "Receipt R-0001"). All money in sen.
 * {@code cashReceivedSen} and {@code changeSen} are 0 for non-cash payments.
 * {@code kayaJars} / {@code kayaJarSen}: counter kaya jars staff added to the bill (already in {@code amountSen}).
 */
public record Payment(String receiptNo,
                      String billTitle,
                      List<String> orderIds,
                      PaymentMethod method,
                      long amountSen,
                      long cashReceivedSen,
                      long changeSen,
                      Instant paidAt,
                      int kayaJars,
                      long kayaJarSen) {

    public Payment {
        orderIds = List.copyOf(orderIds);
    }

    /** A payment with no kaya jars. */
    public Payment(String receiptNo, String billTitle, List<String> orderIds, PaymentMethod method, long amountSen,
                   long cashReceivedSen, long changeSen, Instant paidAt) {
        this(receiptNo, billTitle, orderIds, method, amountSen, cashReceivedSen, changeSen, paidAt, 0, 0);
    }
}
