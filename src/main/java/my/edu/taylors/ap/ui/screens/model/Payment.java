// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.time.Instant;
import java.util.List;

/**
 * A collected bill (frame 19, "Receipt R-0001"). All money in sen.
 * {@code cashReceivedSen} and {@code changeSen} are 0 for non-cash payments.
 */
public record Payment(String receiptNo,
                      String billTitle,
                      List<String> orderIds,
                      PaymentMethod method,
                      long amountSen,
                      long cashReceivedSen,
                      long changeSen,
                      Instant paidAt) {

    public Payment {
        orderIds = List.copyOf(orderIds);
    }
}
