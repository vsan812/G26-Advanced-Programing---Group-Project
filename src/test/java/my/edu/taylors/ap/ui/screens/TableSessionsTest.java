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
        for (int t : new int[] {3, 6}) {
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
                        new SavedChat("OrderSent", "KO-0012", "2026-12-13T07:11:04Z")));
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

    /** Table 6: chat, cart with a note and an allergy; table 3: seated, nothing typed yet. */
    private String seatTable6WithChatAndCart() {
        state.seatTable(3, 2, Instant.now().minus(Duration.ofMinutes(40)));
        state.setDineIn(true);
        state.setSelectedTable(state.findTable(6).orElseThrow());
        state.seatTable(6, 3, Instant.now().minus(Duration.ofMinutes(30)));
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

        // the table is busy and waits for "Return to my table"
        assertEquals(3, state.getSession(6).orElseThrow().pax());
        assertFalse(state.findTable(6).orElseThrow().isFree());
        assertTrue(state.hasParkedChat(6));
        assertTrue(state.getSession(3).isPresent());                 // seated party without a chat: still busy
        assertFalse(state.hasParkedChat(3));

        assertTrue(state.resumeParkedTable(6));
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
