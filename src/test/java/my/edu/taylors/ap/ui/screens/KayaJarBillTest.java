// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.ui.screens;

import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.mine.CounterSale;
import my.edu.taylors.ap.scenario.mine.MyKopitiamRules;
import my.edu.taylors.ap.scenario.mine.MyKopitiamService;
import my.edu.taylors.ap.ui.screens.model.Bill;
import my.edu.taylors.ap.ui.screens.model.Payment;
import my.edu.taylors.ap.ui.screens.model.PaymentMethod;
import my.edu.taylors.ap.ui.screens.model.PriceBreakdown;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.Pricing;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Staff add counter kaya jars to a bill at payment. Totals come from the same Java rules: the orders keep their
 * own K1/K3/K4 prices from MyKopitiamService, the jars add CounterSale's price (no service charge, no container
 * fee, K4 rounding), so the bill total is still a multiple of 5 sen.
 */
class KayaJarBillTest {

    static final String QUILLMARK = "generated";
    private static final int TABLE = 9;
    private static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

    private final AppState state = AppState.get();

    @BeforeEach
    void realHouseRules() throws Exception {
        // the real pricing service with the real menu.json (read only) at 12:00 on a Tuesday: no K1 treat, no K2 rush
        MyKopitiamService service = new MyKopitiamService(
                JsonStore.of(Path.of("scenarios/s1-kopitiam/data/menu.json"),
                        my.edu.taylors.ap.scenario.mine.MenuItem.class).findAll(),
                new MyKopitiamRules(3430, 6, 525, 8),
                Clock.fixed(LocalDateTime.parse("2026-12-15T12:00:00").atZone(KL).toInstant(), KL));
        Pricing.install(service, 8);
        state.setStaffLoggedIn(true);
        state.resetCustomer();
    }

    @AfterEach
    void cleanUp() {
        state.setStaffLoggedIn(true);
        for (Bill bill : state.billsToCollect()) {          // the shared state must not keep unpaid test orders
            state.payBill(bill.key(), PaymentMethod.CASH, bill.price().totalSen(), Instant.now());
        }
        if (state.getSession(TABLE).isPresent()) {
            state.clearTable(TABLE);
        }
        state.setStaffLoggedIn(false);
        state.setSelectedTable(null);
        state.setDineIn(true);
        state.resetCustomer();
        Pricing.install(null, Pricing.SERVICE_CHARGE_PERCENT);   // back to the preview maths for other tests
    }

    /** Sends 1 Teh Tarik + 1 Roti Canai (dine in at TABLE, or takeaway) and returns its bill key. */
    private String sendOrder(boolean dineIn) {
        state.setDineIn(dineIn);
        if (dineIn) {
            state.setSelectedTable(state.findTable(TABLE).orElseThrow());
        }
        assertTrue(state.addToCart(state.findById("teh-tarik").orElseThrow(), 1));
        assertTrue(state.addToCart(state.findById("roti-canai").orElseThrow(), 1));
        SentOrder sent = state.placeOrder(Instant.now());
        return AppState.billKeyOf(sent);
    }

    private void assertJarsAddedOnTop(PriceBreakdown before, PriceBreakdown after, int jars) {
        long jarSen = jars * CounterSale.KAYA_JAR_PRICE_SEN;
        assertEquals(before.subtotalSen() + jarSen, after.subtotalSen(), "jars go into the subtotal");
        assertEquals(before.serviceChargeSen(), after.serviceChargeSen(), "no service charge / container fee on jars");
        assertEquals(before.totalSen() + jarSen, after.totalSen());
        assertEquals(0, after.totalSen() % 5, "K4: the bill total is still a multiple of 5 sen");
        assertEquals(after.subtotalSen() + after.serviceChargeSen() + after.roundingSen(), after.totalSen());
    }

    @Test
    void dineInBillWithOneAndTwoJars() {
        String key = sendOrder(true);
        PriceBreakdown before = state.findBill(key).orElseThrow().price();
        assertTrue(before.serviceChargeSen() > 0, "dine in pays the 8% service charge on the order");

        assertJarsAddedOnTop(before, state.setKayaJars(key, 1).price(), 1);
        assertJarsAddedOnTop(before, state.setKayaJars(key, 2).price(), 2);
        assertEquals(2, state.findBill(key).orElseThrow().kayaJars());
    }

    @Test
    void takeawayBillWithOneAndTwoJars() {
        String key = sendOrder(false);
        PriceBreakdown before = state.findBill(key).orElseThrow().price();
        assertEquals(MyKopitiamRules.CONTAINER_FEE_SEN, before.serviceChargeSen(), "one drink: one container fee");

        assertJarsAddedOnTop(before, state.setKayaJars(key, 1).price(), 1);
        assertJarsAddedOnTop(before, state.setKayaJars(key, 2).price(), 2);
    }

    @Test
    void payingTakesTheJarsAndThenTheBillIsClosed() {
        String key = sendOrder(true);
        long paidBefore = state.paidTodaySen();
        Bill bill = state.setKayaJars(key, 2);
        long total = bill.price().totalSen();

        Payment payment = state.payBill(key, PaymentMethod.CASH, total, Instant.now());

        assertEquals(total, payment.amountSen());
        assertEquals(2, payment.kayaJars());
        assertEquals(3000, payment.kayaJarSen());
        assertEquals(paidBefore + total, state.paidTodaySen(), "Paid today includes the jars");
        assertTrue(state.findBill(key).isEmpty());
        assertThrows(IllegalStateException.class, () -> state.setKayaJars(key, 1), "no jars on a paid bill");
    }

    @Test
    void zeroRemovesTheJarsAndLimitsAreChecked() {
        String key = sendOrder(true);
        long withoutJars = state.findBill(key).orElseThrow().price().totalSen();
        state.setKayaJars(key, 3);

        assertEquals(withoutJars, state.setKayaJars(key, 0).price().totalSen());
        assertEquals(0, state.findBill(key).orElseThrow().kayaJars());
        assertThrows(IllegalArgumentException.class, () -> state.setKayaJars(key, -1));
        assertThrows(IllegalArgumentException.class, () -> state.setKayaJars(key, CounterSale.MAX_JARS_PER_BILL + 1));
    }

    @Test
    void anotherOrderOnTheSameTableKeepsTheJars() {
        String key = sendOrder(true);
        state.setKayaJars(key, 1);
        assertEquals(key, sendOrder(true));
        assertEquals(1, state.findBill(key).orElseThrow().kayaJars());
    }

    @Test
    void onlyLoggedInStaffCanAddJars() {
        String key = sendOrder(true);
        state.setStaffLoggedIn(false);
        assertThrows(IllegalStateException.class, () -> state.setKayaJars(key, 1));
        assertEquals(0, state.findBill(key).orElseThrow().kayaJars());
    }
}
