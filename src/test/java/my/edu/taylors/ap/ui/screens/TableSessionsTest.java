// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude Code, 2026-12-13
package my.edu.taylors.ap.ui.screens;

import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.state.OrderGateway;
import my.edu.taylors.ap.ui.screens.state.TableSessionsFile;
import my.edu.taylors.ap.ui.screens.state.TableSessionsFile.SavedChat;
import my.edu.taylors.ap.ui.screens.state.TableSessionsFile.SavedLine;
import my.edu.taylors.ap.ui.screens.state.TableSessionsFile.SavedTable;
import my.edu.taylors.ap.ui.screens.util.PhoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** A dine-in party survives closing and reopening the app (runtime/table-sessions.json) until "Clear table". */
class TableSessionsTest {

    static final String QUILLMARK = "generated";

    private final AppState state = AppState.get();   // the app's single shared state
    /** Made-up demo numbers (never a real one). */
    private static final String RAW_PHONE = "012-345 6789";
    private static final String PHONE = PhoneId.hash(RAW_PHONE);
    private static final String OTHER_PHONE = PhoneId.hash("019-876 5432");
    private Path dir;

    @BeforeEach
    void setUp() throws Exception {
        dir = Files.createTempDirectory("tables");
        cleanUp();
    }

    @AfterEach
    void cleanUp() {
        state.installTableSessionsFile(null);
        state.installGateway(null);
        for (var bill : state.billsToCollect()) {          // the shared state must not keep unpaid test orders
            state.payBill(bill.key(), my.edu.taylors.ap.ui.screens.model.PaymentMethod.CASH,
                    bill.price().totalSen(), Instant.now());
        }
        for (int t : new int[] {2, 3, 6}) {
            if (state.getSession(t).isPresent() || state.hasParkedChat(t)) {
                state.clearTable(t);
            }
        }
        state.setSelectedTable(null);
        state.resetCustomer();
    }

    // ---- the file on its own --------------------------------------------------------

    @Test
    void saveAndLoadKeepEveryField() {
        TableSessionsFile file = new TableSessionsFile(dir.resolve("table-sessions.json"));
        SavedTable t = new SavedTable(6, 1, 3, "2026-12-13T07:10:02Z", true, "customer-1a2b3c4d",
                List.of("peanut"), true, List.of(new SavedLine("teh-tarik", 2, "Less sugar")),
                List.of(new SavedChat("User", "2 teh tarik", "2026-12-13T07:11:00Z"),
                        new SavedChat("Bot", "Done! Order **KO-0012**", "2026-12-13T07:11:04Z"),
                        new SavedChat("OrderSent", "KO-0012", "2026-12-13T07:11:04Z")), PHONE);
        file.save(List.of(t));
        assertEquals(List.of(t), file.load());
    }

    @Test
    void missingOrBrokenFileLoadsAsNoTables() throws Exception {
        assertTrue(new TableSessionsFile(dir.resolve("missing.json")).load().isEmpty());

        Path broken = dir.resolve("broken.json");
        Files.writeString(broken, "{not json");
        assertTrue(new TableSessionsFile(broken).load().isEmpty());

        assertDoesNotThrow(() -> state.installTableSessionsFile(new TableSessionsFile(broken)));
        assertTrue(state.getSession(6).isEmpty());
        assertFalse(state.hasParkedChat(6));
    }

    // ---- through the app's own AppState code ----------------------------------------

    /** Table 6 (linked to PHONE): chat, cart with a note and an allergy; table 3: seated, no phone, nothing typed. */
    private String seatTable6WithChatAndCart() {
        state.seatTable(3, 2, Instant.now().minus(Duration.ofMinutes(40)));
        state.setDineIn(true);
        state.setSelectedTable(state.findTable(6).orElseThrow());
        assertEquals(AppState.TableEntry.NEW,
                state.enterTable(6, 3, PHONE, Instant.now().minus(Duration.ofMinutes(30))));
        MenuItem tehTarik = state.findById("teh-tarik").orElseThrow();
        state.appendChat(new ChatEntry.User("2 teh tarik less sugar"));
        state.appendChat(new ChatEntry.Tools(List.of("quoteOrder")));                 // not saved: rebuilt
        state.appendChat(new ChatEntry.Bot("Done! Order **KO-0012** is in the kitchen."));
        state.appendChat(new ChatEntry.Suggestions(List.of("kopi-o")));             // not saved: rebuilt
        state.appendChat(new ChatEntry.OrderSent("KO-0012"));
        assertTrue(state.addToCart(tehTarik, 2));
        state.setNote(tehTarik, "Less sugar");
        state.addAllergy("peanut");
        state.setAllergyAnswered(true);
        return state.sessionId();
    }

    /** Closes the "app" (park + save), then starts a fresh one from a copy of the file. */
    private TableSessionsFile restart(TableSessionsFile running) throws Exception {
        state.parkForShutdown();
        Path copy = dir.resolve("after-restart.json");
        Files.copy(running.file(), copy, StandardCopyOption.REPLACE_EXISTING);
        // forget everything in memory, as a new process would (the running file is detached first)
        state.installTableSessionsFile(null);
        state.clearTable(6);
        state.clearTable(3);
        state.setSelectedTable(null);
        state.resetCustomer();
        assertTrue(state.getSession(6).isEmpty());

        TableSessionsFile reopened = new TableSessionsFile(copy);
        state.installTableSessionsFile(reopened);
        return reopened;
    }

    @Test
    void seatedPartySurvivesARestartAndReturnsWithTheSameSession() throws Exception {
        TableSessionsFile file = new TableSessionsFile(dir.resolve("table-sessions.json"));
        state.installTableSessionsFile(file);
        String sessionId = seatTable6WithChatAndCart();

        restart(file);

        // the table is busy and waits for the same phone number
        assertEquals(3, state.getSession(6).orElseThrow().pax());
        assertFalse(state.findTable(6).orElseThrow().isFree());
        assertTrue(state.hasParkedChat(6));
        assertTrue(state.getSession(3).isPresent());                 // seated party without a chat: still busy
        assertFalse(state.hasParkedChat(3));
        assertTrue(state.hasPhone(6), "the phone link survives the restart");

        assertEquals(AppState.TableEntry.RESUMED, state.enterTable(6, 3, PHONE, Instant.now()));
        assertEquals(sessionId, state.sessionId(), "same session id: AI chat memory and orders come back");
        List<ChatEntry> chat = state.getChatLog();
        assertEquals(List.of(new ChatEntry.User("2 teh tarik less sugar"),
                new ChatEntry.Bot("Done! Order **KO-0012** is in the kitchen."),
                new ChatEntry.OrderSent("KO-0012")), chat);
        assertTrue(state.chatTime(chat.get(0)).isPresent());
        CartLine line = state.cartLines().get(0);
        assertEquals("teh-tarik", line.item().id());
        assertEquals(2, line.quantity());
        assertEquals("Less sugar", line.note());
        assertTrue(state.getAllergies().contains("peanut"));
        assertTrue(state.allergiesKnown());
        assertFalse(state.isAwaitingAllergyCheck());
    }

    @Test
    void clearTableRemovesOnlyThatTableFromTheFile() throws Exception {
        TableSessionsFile file = new TableSessionsFile(dir.resolve("table-sessions.json"));
        state.installTableSessionsFile(file);
        seatTable6WithChatAndCart();
        TableSessionsFile reopened = restart(file);

        state.clearTable(6);

        List<Integer> saved = reopened.load().stream().map(SavedTable::tableNo).toList();
        assertEquals(List.of(3), saved);
        assertFalse(state.hasParkedChat(6));
        assertTrue(state.getSession(6).isEmpty());
    }

    @Test
    void restoredOrdersKeepTheirPaidAndReadyStatus() throws Exception {
        TableSessionsFile file = new TableSessionsFile(dir.resolve("table-sessions.json"));
        state.installTableSessionsFile(file);
        String sessionId = seatTable6WithChatAndCart();
        Instant placed = Instant.now().minus(Duration.ofMinutes(20));
        state.installGateway(new FakeOrders(sessionId, List.of(
                new OrderGateway.Placed("KO-0011", true, 6, placed, false,
                        List.of(new OrderGateway.Line("D01", 1, "")), "COMPLETED"),
                new OrderGateway.Placed("KO-0012", true, 6, placed, false,
                        List.of(new OrderGateway.Line("D01", 2, "Less sugar")), "READY"))));

        restart(file);

        // loaded before the customer comes back, so staff see the right amount
        assertTrue(state.findSentOrder("KO-0011").orElseThrow().isPaid());
        assertFalse(state.findSentOrder("KO-0012").orElseThrow().isPaid());
        assertFalse(state.findSentOrder("KO-0012").orElseThrow().isInKitchen());
        assertEquals(state.findSentOrder("KO-0012").orElseThrow().order().price().totalSen(), state.tableDueSen(6));
        assertThrows(IllegalStateException.class, () -> state.clearTable(6));   // KO-0012 is still unpaid
        assertTrue(state.hasParkedChat(6), "a refused Clear table keeps the parked chat");
        assertTrue(state.hasPhone(6), "and the phone link, so the customer can still get back in");
    }

    // ---- phone number per table -----------------------------------------------------

    @Test
    void wrongPhoneIsRefusedAndTheTableWaitsAfterThreeTries() {
        seatTable6WithChatAndCart();
        state.customerLogout();
        Instant now = Instant.now();

        assertEquals(AppState.TableEntry.WRONG, state.enterTable(6, 3, OTHER_PHONE, now));
        assertEquals(AppState.MAX_WRONG_TRIES - 1, state.wrongTriesLeft(6));
        assertEquals(AppState.TableEntry.WRONG, state.enterTable(6, 3, OTHER_PHONE, now));
        assertEquals(AppState.TableEntry.LOCKED, state.enterTable(6, 3, OTHER_PHONE, now));
        assertTrue(state.getChatLog().isEmpty(), "a wrong number never shows the table's chat");
        // even the right number waits during the cooldown
        assertEquals(AppState.TableEntry.LOCKED, state.enterTable(6, 3, PHONE, now.plusSeconds(10)));

        Instant later = now.plus(AppState.WRONG_TRY_COOLDOWN).plusSeconds(1);
        assertEquals(AppState.TableEntry.RESUMED, state.enterTable(6, 3, PHONE, later));
        assertEquals(new ChatEntry.User("2 teh tarik less sugar"), state.getChatLog().get(0));
        assertEquals(AppState.MAX_WRONG_TRIES, state.wrongTriesLeft(6), "a right number resets the count");
    }

    @Test
    void tappingAParkedTableNoLongerOpensItsChat() {
        seatTable6WithChatAndCart();
        state.customerLogout();

        state.setSelectedTable(state.findTable(6).orElseThrow());   // the next customer taps table 6

        assertTrue(state.getChatLog().isEmpty());
        assertEquals(0, state.cartCount());
        assertTrue(state.getAllergies().isEmpty());
        assertTrue(state.hasParkedChat(6), "the chat still waits for its own customer");
    }

    @Test
    void samePhoneCannotTakeASecondTable() {
        seatTable6WithChatAndCart();
        state.customerLogout();

        assertEquals(AppState.TableEntry.PHONE_IN_USE, state.enterTable(2, 2, PHONE, Instant.now()));
        assertTrue(state.getSession(2).isEmpty());
    }

    @Test
    void changingTableBeforeOrderingMovesThePhone() {
        // seated just now, so no order from another test in this shared state counts as "already ordered here"
        state.setDineIn(true);
        assertEquals(AppState.TableEntry.NEW, state.enterTable(6, 3, PHONE, Instant.now()));
        state.appendChat(new ChatEntry.User("hello"));
        assertFalse(state.isTableLocked());

        assertEquals(AppState.TableEntry.NEW, state.enterTable(2, 2, PHONE, Instant.now()));

        assertTrue(state.hasPhone(2));
        assertFalse(state.hasPhone(6));
        assertTrue(state.getSession(6).isEmpty(), "the old table is free again");
        assertEquals(2, state.getTableNo());
        assertFalse(state.getChatLog().isEmpty(), "the customer keeps their chat");
    }

    @Test
    void anotherCustomerOnTheSameDeviceCanUseAnotherTable() {
        seatTable6WithChatAndCart();
        state.customerLogout();

        assertEquals(AppState.TableEntry.NEW, state.enterTable(2, 2, OTHER_PHONE, Instant.now()));
        assertTrue(state.getChatLog().isEmpty());
        assertTrue(state.hasParkedChat(6));
        assertTrue(state.hasPhone(6));
    }

    @Test
    void clearTableForgetsThePhone() {
        seatTable6WithChatAndCart();
        state.customerLogout();

        state.clearTable(6);

        assertFalse(state.hasPhone(6));
        assertFalse(state.hasParkedChat(6));
        // the next party can link their own number
        assertEquals(AppState.TableEntry.NEW, state.enterTable(6, 2, OTHER_PHONE, Instant.now()));
    }

    @Test
    void savedFileHoldsOnlyTheHashNeverTheNumber() throws Exception {
        TableSessionsFile file = new TableSessionsFile(dir.resolve("table-sessions.json"));
        state.installTableSessionsFile(file);
        seatTable6WithChatAndCart();
        state.parkForShutdown();

        String json = Files.readString(file.file());
        assertTrue(PHONE.matches("ph-[0-9a-f]{12}"));
        assertTrue(json.contains(PHONE));
        assertFalse(json.contains("3456789"), json);
        assertFalse(json.contains(RAW_PHONE), json);
    }

    @Test
    void oldFileWithoutPhoneNeedsStaff() throws Exception {
        Path old = dir.resolve("old.json");
        Files.writeString(old, "[{\"tableNo\":6,\"sessionNo\":1,\"pax\":3,\"seatedAt\":\"2026-12-13T07:10:02Z\","
                + "\"parked\":true,\"sessionId\":\"customer-0ld0ld00\",\"allergies\":[],\"allergyAnswered\":false,"
                + "\"cart\":[],\"chat\":[{\"kind\":\"User\",\"text\":\"hello\",\"at\":null}]}]");

        state.installTableSessionsFile(new TableSessionsFile(old));

        assertTrue(state.getSession(6).isPresent());
        assertTrue(state.hasParkedChat(6));
        assertFalse(state.hasPhone(6));
        assertEquals(AppState.TableEntry.NEEDS_STAFF, state.enterTable(6, 3, PHONE, Instant.now()));
        assertTrue(state.getChatLog().isEmpty());
    }

    /** orders.json stand-in: the given orders belong to one session. */
    private record FakeOrders(String owner, List<Placed> orders) implements OrderGateway {
        @Override
        public List<Placed> ordersOf(String sessionId) {
            return owner.equals(sessionId) ? orders : List.of();
        }

        @Override
        public String place(String sessionId, List<CartLine> lines, boolean dineIn, int tableNo) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void cancel(String sessionId, String orderId) {
        }

        @Override
        public void complete(String orderId) {
        }

        @Override
        public void completeTable(int tableNo) {
        }

        @Override
        public void ready(String orderId) {
        }

        @Override
        public Snapshot today(String excludeSession) {
            return Snapshot.EMPTY;
        }
    }
}
