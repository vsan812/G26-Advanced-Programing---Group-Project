// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude Code, 2026-12-13
package my.edu.taylors.ap.scenario;

import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.*;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.*;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for MyKopitiamService. These tests verify our Java house rules directly
 * without calling the AI model, using a fixed clock so time-based rules (K1 and K2)
 * always produce the same results.
 */
class MyServiceTest {

    static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

    // Group G26 seeded rules:
    // T = RM34.30 (3430 sen), N = 6 Teh Tarik cap, H = 08:45 ((8 x 60) + 45 = 525 min), S = 8% service charge
    static final MyKopitiamRules RULES = new MyKopitiamRules(3430, 6, 525, 8);

    static final List<MenuItem> MENU = List.of(
            new MenuItem("D01", "Teh Tarik", "DRINK", 280, List.of("dairy"), true),
            new MenuItem("D02", "Kopi O", "DRINK", 220, List.of(), true),
            new MenuItem("F01", "Nasi Lemak Biasa", "FOOD", 550, List.of("peanut", "egg", "fish"), true),
            new MenuItem("F03", "Roti Canai", "FOOD", 180, List.of("gluten", "dairy"), true),
            new MenuItem("K01", "Kaya Toast", "SNACK", 380, List.of("gluten", "egg", "dairy"), true),
            new MenuItem("S02", "Kuih Lapis", "SNACK", 150, List.of(), false));

    static Clock at(String isoLocal) {
        return Clock.fixed(LocalDateTime.parse(isoLocal).atZone(KL).toInstant(), KL);
    }

    static MyKopitiamService serviceAt(String isoLocal) {
        return new MyKopitiamService(MENU, RULES, at(isoLocal));
    }

    // K1 – Afternoon Treat (15:00 to 17:59, subtotal >= RM34.30 / 3430 sen)
    // Case 1: Exactly at the subtotal threshold (RM34.30 vs RM34.29)
    @Test
    void k1_case1_atThreshold_3430Sen_qualifies() throws RuleViolationException {
        // Time: 16:00 -> (16 x 60) + 0 = 960 min
        // Subtotal: 4xD01 + 3xD02 + 3xF01 = 1120 + 660 + 1650 = 3430 sen.
        // Check: 3430 >= 3430 -> True (qualifies for 1 free Kaya Toast)
        Quote q = serviceAt("2026-11-26T16:00").quote(List.of(
                new OrderRequest.OrderLine("D01", 4, ""),
                new OrderRequest.OrderLine("D02", 3, ""),
                new OrderRequest.OrderLine("F01", 3, "")), true);
        assertEquals(3430, q.subtotalSen());
        assertTrue(q.freeToastApplied());
    }

    @Test
    void k1_case1_belowThreshold_doesNotQualify() throws RuleViolationException {
        // Time: 16:00 -> (16 x 60) + 0 = 960 min
        // Subtotal: 4xD01 + 3xD02 + 2xF01 = 1120 + 660 + 1100 = 2880 sen
        // Check: 3429 >= 3430 -> False (1 sen below threshold, does not qualify)
        Quote q = serviceAt("2026-11-26T16:00").quote(List.of(
                new OrderRequest.OrderLine("D01", 4, ""),
                new OrderRequest.OrderLine("D02", 3, ""),
                new OrderRequest.OrderLine("F01", 2, "")), true);
        assertEquals(2880, q.subtotalSen());
        assertFalse(q.freeToastApplied());
    }

    // Case 2: Exactly at the time cutoff (17:59 vs 18:00)
    @Test
    void k1_case2_at1759_qualifies() throws RuleViolationException {
        // Time: 17:59 -> (17 x 60) + 59 = 1079 min
        // 4xD01 + 3xD02 + 3xF01 = 1120 + 660 + 1650 = 3430 sen.
        // Check: 1079 >= 900 AND 1079 < 1080 -> True (still within time cutoff, qualifies)
        Quote q = serviceAt("2026-11-26T17:59").quote(List.of(
                new OrderRequest.OrderLine("D01", 4, ""),
                new OrderRequest.OrderLine("D02", 3, ""),
                new OrderRequest.OrderLine("F01", 3, "")), true);
        assertTrue(q.freeToastApplied());
    }

    @Test
    void k1_case2_at1800_doesNotQualify() throws RuleViolationException {
        // Time: 18:00 -> (18 x 60) + 0 = 1080 min
        // 4xD01 + 3xD02 + 3xF01 = 1120 + 660 + 1650 = 3430 sen.
        // Check: 1080 >= 900 AND 1080 < 1080 -> False (at exact time cutoff, does not qualify)
        Quote q = serviceAt("2026-11-26T18:00").quote(List.of(
                new OrderRequest.OrderLine("D01", 4, ""),
                new OrderRequest.OrderLine("D02", 3, ""),
                new OrderRequest.OrderLine("F01", 3, "")), true);
        assertFalse(q.freeToastApplied());
    }

    // K2 – Rush-Hour Cap (Mon-Fri before 08:45 (525 min), max 6 Teh Tarik (D01))
    // Case 1: Exactly at the time cutoff (08:44 vs 08:45 on weekday)
    @Test
    void k2_case1_at0844_7TehTarik_throws() {
        // Date: 2026-11-24 (Tuesday -> weekday = true)
        // Time: 08:44 -> (8 x 60) + 44 = 524 min; cutoff 08:45 = (8 x 60) + 45 = 525 min
        // Check: weekday (true) AND 524 < 525 (true) AND 7 > 6 (true) -> throws RushHourLimitException
        MyKopitiamService s = serviceAt("2026-11-24T08:44");
        assertThrows(RushHourLimitException.class, //parameter 1: Expected error
                () -> s.quote(List.of(new OrderRequest.OrderLine("D01", 7,"")), false)); //parameter 2: Code to run
    }


    @Test
    void k2_case1_at0845_7TehTarik_isAllowed() {
        // Date: 2026-11-24 (Tuesday -> weekday = true)
        // Time: 08:45 -> (8 x 60) + 45 = 525 min; cutoff = 525 min
        // Check: weekday (true) AND 525 < 525 (false) -> cap no longer applies, order proceeds
        MyKopitiamService s = serviceAt("2026-11-24T08:45");
        assertDoesNotThrow(() -> s.quote(List.of(new OrderRequest.OrderLine("D01", 7,"")), false)); // only 1 parameter as there is no error
    }

    //Case 2: Exactly at the maximum quantity
    @Test
    void k2_case2_sixTehTarik_atMaximum_isAllowed() {
        // Date: 2026-11-26 (Thursday -> weekday = true)
        // Time: 08:00 -> (8 x 60) + 0 = 480 min (< 525 min cutoff)
        // Check: weekday (true) AND 480 < 525 (true) AND 6 > 6 (false) -> allowed at exact cap
        MyKopitiamService s = serviceAt("2026-11-26T08:00");
        assertDoesNotThrow(() -> s.quote(List.of(new OrderRequest.OrderLine("D01", 6,"")), false));
    }

    @Test
    void k2_case2_sevenTehTarik_overMaximum_throws() {
        // Date: 2026-11-26 (Thursday -> weekday = true)
        // Time: 08:00 -> (8 x 60) + 0 = 480 min (< 525 min cutoff)
        // Check: weekday (true) AND 480 < 525 (true) AND 7 > 6 (true) -> throws RushHourLimitException
        MyKopitiamService s = serviceAt("2026-11-26T08:00");
        assertThrows(RushHourLimitException.class,
                () -> s.quote(List.of(new OrderRequest.OrderLine("D01", 7,"")), false));
    }

    @Test
    void k2_duplicateLinesAreMergedBeforeTheCap() {
        // Date: 2026-11-26 (Thursday), Time: 08:00 -> 480 min (< 525 min)
        // Quantities: 4 + 3 = 7 Teh Tarik (> 6 cap) -> throws RushHourLimitException
        MyKopitiamService s = serviceAt("2026-11-26T08:00");
        assertThrows(RushHourLimitException.class,
                () -> s.quote(MyKopitiamService.parseItems("D01x4,D01x3"), false));
    }

    // K3 – Charges (8% dine-in half-up vs RM0.20 / 20 sen per drink takeaway)
    // Case 1: Half-up rounding threshold on dine-in (RM10.06 vs RM10.07)
    @Test
    void k3_case1_1006Sen_roundsDownServiceCharge() {
        // Subtotal: RM10.06 x 100 = 1006 sen
        // Service charge: (1006 x 8) / 100 = 80.48 sen
        // Half-up check: 0.48 < 0.50 -> rounds down to 80 sen
        assertEquals(80, Money.percentOf(1006, 8));
    }

    @Test
    void k3_case1_1007Sen_roundsUpServiceCharge() {
        // Subtotal: RM10.07 x 100 = 1007 sen
        // Service charge: (1007 x 8) / 100 = 80.56 sen
        // Half-up check: 0.56 >= 0.50 -> rounds up to 81 sen
        assertEquals(81, Money.percentOf(1007, 8));
    }

    // Case 2: Dine in vs Takeaway with drink count (0 drinks vs 3 drinks)
    @Test
    void k3_case2_takeaway_zeroDrinks_noContainerFee() throws RuleViolationException {
        // Time: 10:00 (outside K1 window), dineIn = false, 1 x F03 (180 sen), drinkUnits = 0
        // Calculation: service = 0 sen, containerFee = 20 x 0 = 0 sen
        MyKopitiamService s = serviceAt("2026-11-26T10:00");
        Quote q = s.quote(List.of(new OrderRequest.OrderLine("F03", 1,"")), false);
        assertEquals(0, q.serviceChargeSen());
        assertEquals(0, q.containerFeeSen());
    }

    @Test
    void k3_case2_takeaway_threeDrinks_pays60SenContainerFee() throws RuleViolationException {
        // Time: 10:00 (outside K1 window), dineIn = false, 3 x D01 (840 sen), drinkUnits = 3
        // Calculation: service = 0 sen, containerFee = 20 x 3 = 60 sen -> total = 840 + 60 = 900 sen
        MyKopitiamService s = serviceAt("2026-11-26T10:00");
        Quote q = s.quote(List.of(new OrderRequest.OrderLine("D01", 3,"")), false);
        assertEquals(0, q.serviceChargeSen());
        assertEquals(60, q.containerFeeSen());
        assertEquals(900, q.totalSen());
    }

    @Test
    void k3_case2_dineIn_threeDrinks_paysServiceChargeNotContainerFee() throws RuleViolationException {
        // Time: 10:00 (outside K1 window), dineIn = true, 3 x D01 (840 sen), drinkUnits = 3
        // Calculation: service = (840 x 8) / 100 = 67.2 -> 67 sen, containerFee = 0 sen
        // Total: 840 + 67 = 907 sen -> rounds down to 905 sen
        MyKopitiamService s = serviceAt("2026-11-26T10:00");
        Quote q = s.quote(List.of(new OrderRequest.OrderLine("D01", 3,"")), true);
        assertEquals(0, q.containerFeeSen());
        assertEquals(67, q.serviceChargeSen());
        assertEquals(905, q.totalSen());
    }

    // K4 – Rounding (Malaysian 5-sen rounding: remainder <= 2 down, >= 3 up)
    // Case 1: 5 sen rounding threshold  (RM10.82 vs RM10.83 vs RM10.85)
    @Test
    void k4_case1_1082Sen_roundsDownTo1080() {
        // Unrounded: RM10.82 x 100 = 1082 sen; remainder = 1082 % 5 = 2
        // Check: 2 <= 2 -> rounds down by 2 sen to 1080 sen (RM10.80)
        assertEquals(1080, Money.roundToNearest5Sen(1082));
    }

    @Test
    void k4_case1_1083Sen_roundsUpTo1085() {
        // Unrounded: RM10.83 x 100 = 1083 sen; remainder = 1083 % 5 = 3
        // Check: 3 >= 3 -> rounds up by 2 sen to 1085 sen (RM10.85)
        assertEquals(1085, Money.roundToNearest5Sen(1083));
    }

    @Test
    void k4_case1_1085Sen_staysTheSame() {
        // Unrounded: RM10.85 x 100 = 1085 sen; remainder = 1085 % 5 = 0
        // Check: 0 == 0 -> stays unchanged at 1085 sen (RM10.85)
        assertEquals(1085, Money.roundToNearest5Sen(1085));
    }

    // Case 2: Very small total near zero (RM0.02 vs RM0.03)
    @Test
    void k4_case2_2Sen_roundsDownToZero() {
        // Unrounded: RM0.02 x 100 = 2 sen; remainder = 2 % 5 = 2
        // Check: 2 <= 2 -> rounds down by 2 sen to 0 sen (RM0.00)
        assertEquals(0, Money.roundToNearest5Sen(2));
    }

    @Test
    void k4_case2_3Sen_roundsUpToFive() {
        // Unrounded: RM0.03 x 100 = 3 sen; remainder = 3 % 5 = 3
        // Check: 3 >= 3 -> rounds up by 2 sen to 5 sen (RM0.05)
        assertEquals(5, Money.roundToNearest5Sen(3));
    }

    // Input & Menu Validation Exceptions

    @Test
    void badInputRaisesSpecificExceptions() {
        MyKopitiamService s = serviceAt("2026-11-26T12:00");

        // 1. Unknown item code ("Z99") -> throws UnknownMenuItemException
        assertThrows(UnknownMenuItemException.class, () -> s.quote(MyKopitiamService.parseItems("Z99x1"), true));

        // 2. Sold-out item ("S02", Kuih Lapis has available = false) -> throws ItemUnavailableException
        assertThrows(ItemUnavailableException.class, () -> s.quote(MyKopitiamService.parseItems("S02x1"), true));

        // 3. Invalid quantity (0 is outside the allowed 1..20 range) -> throws InvalidQuantityException
        assertThrows(InvalidQuantityException.class, () -> s.quote(MyKopitiamService.parseItems("D02x0"), true));

        // 4. Malformed order text ("two teh tarik" is not CODExQTY format) -> throws OrderFormatException
        assertThrows(OrderFormatException.class, () -> MyKopitiamService.parseItems("two teh tarik"));
    }

    // Bug 1: within RM5 of the free toast, the K1 reminder is shown ONCE per quote; "place it anyway" places it.
    @Test
    void k1_reminderShownOncePerQuote_thenPlaceOrderPlacesIt() throws Exception {
        java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("tools");
        MyKopitiamTools tools = new MyKopitiamTools(serviceAt("2026-12-14T15:30"),   // Monday 15:30
                my.edu.taylors.ap.data.JsonStore.of(dir.resolve("orders.json"), OrderRecord.class),
                my.edu.taylors.ap.data.JsonStore.of(dir.resolve("quotes.json"), StoredQuote.class),
                at("2026-12-14T15:30"));
        String items = "F01x5,D01x1,F03x1";            // 2750 + 280 + 180 = 3210 sen, RM2.20 under RM34.30

        tools.quoteOrder("chat-1", items, false);
        assertTrue(tools.placeOrder("chat-1", "TAKEAWAY").contains("away from a free Kaya Toast"));
        assertTrue(tools.placeOrder("chat-1", "TAKEAWAY").startsWith("Order KO-0001 placed"));   // "place it anyway"

        // a new quote gets its own reminder once, then places
        tools.quoteOrder("chat-1", items, false);
        assertTrue(tools.placeOrder("chat-1", "TAKEAWAY").contains("away from a free Kaya Toast"));
        assertTrue(tools.placeOrder("chat-1", "TAKEAWAY").startsWith("Order KO-0002 placed"));
    }

    @Test
    void itemCodeAfterColonIsAFormatErrorNotANote() throws Exception {
        // 13 Dec trace: the AI sent "D01x2:F03x1" and Roti Canai was silently dropped as a "note"
        assertThrows(OrderFormatException.class, () -> MyKopitiamService.parseItems("D01x2:F03x1"));
        // a real note still works
        List<OrderRequest.OrderLine> ok = MyKopitiamService.parseItems("D01x2:less sweet,F03x1");
        assertEquals(2, ok.size());
        assertEquals("less sweet", ok.get(0).note());
    }

}
