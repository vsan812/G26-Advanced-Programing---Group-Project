// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-12
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.state;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import my.edu.taylors.ap.ui.screens.model.Bill;
import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.model.DiningTable;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.model.OrderDraft;
import my.edu.taylors.ap.ui.screens.model.Payment;
import my.edu.taylors.ap.ui.screens.model.PaymentMethod;
import my.edu.taylors.ap.ui.screens.model.SampleMenu;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.model.TableSession;
import my.edu.taylors.ap.ui.screens.util.Pricing;

/**
 * Data shared between screens (singleton). Plain Java – no JavaFX types – so it can be unit
 * tested and later backed by the group project's services.
 *
 * Listeners are screen-scoped: {@code SceneNavigator} calls {@link #clearScreenListeners()}
 * before it loads the next screen, so old controllers are never notified.
 */
public final class AppState {

    /** Allergen chips, in the order shown in Figma frame 8, plus two common extras. */
    public static final List<String> KNOWN_ALLERGENS = List.of(
            "peanut", "egg", "fish", "gluten", "dairy", "shellfish", "soy", "tree nut", "sesame");

    public static final int MIN_PAX = 1;
    public static final int TAKEAWAY_MAX_PAX = 10;
    public static final LocalTime OPEN_TIME = LocalTime.of(7, 0);
    public static final LocalTime CLOSE_TIME = LocalTime.of(22, 0);
    /** "You can cancel within 5 minutes" (the real rule). */
    public static final Duration CANCEL_WINDOW = Duration.ofMinutes(5);   // same as the real rule

    public enum Language { EN, BM }

    private static final AppState INSTANCE = new AppState();

    private final List<MenuItem> menu = new ArrayList<>(SampleMenu.items());
    private final List<DiningTable> tables = new ArrayList<>();
    private final Map<String, Integer> cartQty = new LinkedHashMap<>();
    private final Map<String, String> cartNotes = new LinkedHashMap<>();
    private final Set<String> allergies = new LinkedHashSet<>();
    private final List<SentOrder> sentOrders = new ArrayList<>();
    private final List<ChatEntry> chatLog = new ArrayList<>();
    /** Today's stock limit per item id: -1 = unlimited, otherwise total portions for today. */
    private final Map<String, Integer> stockLimit = new LinkedHashMap<>();
    /** Parties currently seated, by table number. */
    private final Map<Integer, TableSession> sessions = new LinkedHashMap<>();
    private final Map<Integer, Integer> lastSessionNo = new LinkedHashMap<>();
    private final List<Payment> payments = new ArrayList<>();
    private final List<String> quickReplies = new ArrayList<>();
    /** When each chat entry was shown (identity map: two identical messages are still two entries). */
    private final Map<ChatEntry, Instant> chatTimes = new java.util.IdentityHashMap<>();
    /** Chats of tables whose customer logged out; they stay until staff press "Clear table". */
    private final Map<Integer, Workspace> parked = new LinkedHashMap<>();
    /** Phone id ("ph-..." hash, never the number) linked to each seated table; only it can get back in. */
    private final Map<Integer, String> tablePhone = new LinkedHashMap<>();
    /** Wrong phone numbers typed per table since the last right one. */
    private final Map<Integer, Integer> wrongTries = new LinkedHashMap<>();
    /** A table that had {@link #MAX_WRONG_TRIES} wrong numbers refuses every number until this time. */
    private final Map<Integer, Instant> lockedUntil = new LinkedHashMap<>();
    /** Phone id of the customer using the app right now (null: nobody has entered a table). */
    private String activePhone;

    public static final int MAX_WRONG_TRIES = 3;
    public static final Duration WRONG_TRY_COOLDOWN = Duration.ofSeconds(60);

    /** What happened when a customer typed their phone number for a dine-in table. */
    public enum TableEntry {
        /** Free table: it is now linked to this phone. */
        NEW,
        /** Same phone as the table's: the customer is back with their chat, cart and orders. */
        RESUMED,
        /** Not the table's phone. */
        WRONG,
        /** Too many wrong numbers: wait {@link #WRONG_TRY_COOLDOWN} (or ask staff). */
        LOCKED,
        /** The table is busy but has no phone (saved before phones were used, or an order from elsewhere). */
        NEEDS_STAFF,
        /** This phone is already linked to another table. */
        PHONE_IN_USE
    }

    /** Everything a customer has on screen for one table. */
    private record Workspace(List<ChatEntry> chat, Map<ChatEntry, Instant> times, List<String> quick,
                             Map<String, Integer> qty, Map<String, String> notes, Set<String> allergies,
                             String sessionId, boolean awaitingAllergy, boolean allergyAnswered) {
    }

    /** runtime/table-sessions.json when installed by RealScreensApp; null = nothing is saved (preview, tests). */
    private TableSessionsFile tableFile;

    private final List<Runnable> cartListeners = new ArrayList<>();
    private final List<Runnable> allergyListeners = new ArrayList<>();
    private final List<Runnable> languageListeners = new ArrayList<>();
    private final List<Runnable> orderListeners = new ArrayList<>();
    private final List<Runnable> quickReplyListeners = new ArrayList<>();
    private final List<Consumer<ChatEntry>> chatListeners = new ArrayList<>();

    private boolean dineIn = true;
    private DiningTable selectedTable;
    private int pax = 3;
    private int ordersAhead = SampleMenu.sampleOrdersAhead();
    /** Real orders (orders.json) when installed by RealScreensApp; null in the standalone preview. */
    private OrderGateway gateway;
    /** Identifies this customer's chat session towards the real tools (needed to cancel an order). */
    private String sessionId = newSessionId();
    /** The real AI agent when installed by RealScreensApp; null in the standalone preview. */
    private AiGateway ai;
    /** The real structured-extraction action (B3) when installed by RealScreensApp; null otherwise. */
    private StructuredGateway structured;
    private Language language = Language.EN;
    private int takeawaySeq;
    private int receiptSeq;
    private String receiptOrderId;
    private String selectedBillKey;
    private boolean staffLoggedIn;
    private int cartVersion;
    private boolean awaitingAllergyCheck;

    private AppState() {
        // Sample floor plan from Figma frame 2 (12 tables). Table/pax selection is not in the
        // K1-K5 house rules – UI only until the group decides.
        int[] seats = {2, 2, 4, 4, 4, 4, 6, 6, 4, 4, 8, 2};
        for (int i = 0; i < seats.length; i++) {
            tables.add(new DiningTable(i + 1, seats[i], DiningTable.Status.FREE));
        }
        selectedTable = tables.get(5); // Figma shows table 6 selected
        for (MenuItem item : menu) {
            stockLimit.put(item.id(), item.stockLeft());
        }
    }

    public static AppState get() {
        return INSTANCE;
    }

    // ---- seating ------------------------------------------------------------------

    public boolean isDineIn() {
        return dineIn;
    }

    public void setDineIn(boolean dineIn) {
        this.dineIn = dineIn;
    }

    public List<DiningTable> getTables() {
        return Collections.unmodifiableList(tables);
    }

    public Optional<DiningTable> getSelectedTable() {
        return Optional.ofNullable(selectedTable);
    }

    /**
     * Only marks the table chosen on the seating screen. A parked chat is NOT restored here: that happens in
     * {@link #enterTable} after the right phone number, so nobody can open another party's chat with one tap.
     */
    public void setSelectedTable(DiningTable table) {
        this.selectedTable = table;
    }

    // ---- phone number per table ---------------------------------------------------------

    /** True when the customer using the app now is the one linked to this table (no phone needed again). */
    public boolean isActiveCustomerTable(int tableNo) {
        return activePhone != null && activePhone.equals(tablePhone.get(tableNo));
    }

    /** Phone id of the customer using the app now, or null. */
    public String activePhoneId() {
        return activePhone;
    }

    /** True when a phone is linked to this table, so its customer can get back in with that number. */
    public boolean hasPhone(int tableNo) {
        return tablePhone.containsKey(tableNo);
    }

    /**
     * "Start ordering" for dine in, after the customer typed their phone ({@code phoneId} from PhoneId.hash).
     * A free table is linked to the phone; a seated table opens only for the same phone, with its chat, cart
     * and orders. After {@link #MAX_WRONG_TRIES} wrong numbers the table refuses for {@link #WRONG_TRY_COOLDOWN}.
     */
    public TableEntry enterTable(int tableNo, int partySize, String phoneId, Instant now) {
        DiningTable table = findTable(tableNo)
                .orElseThrow(() -> new IllegalArgumentException("No table " + tableNo));
        if (phoneId == null || phoneId.isBlank()) {
            throw new IllegalArgumentException("phone id is required");
        }
        boolean busy = sessions.containsKey(tableNo) || !table.isFree();

        if (phoneId.equals(activePhone)) {
            Integer current = tableOfPhone(phoneId);
            if (current != null && current == tableNo) {      // back on the seating screen, same table
                selectedTable = table;
                dineIn = true;
                seatTable(tableNo, partySize, now);           // only the party size can change
                saveTables();
                return TableEntry.RESUMED;
            }
            if (current != null && !busy && !hasActiveOrders(current)) {
                // "Change table" before ordering: the old table is freed and the phone moves with the customer
                sessions.remove(current);
                tablePhone.remove(current);
                refreshTables();
            }
        }

        if (!busy) {
            if (tablePhone.containsValue(phoneId)) {
                return TableEntry.PHONE_IN_USE;
            }
            selectedTable = table;
            dineIn = true;
            tablePhone.put(tableNo, phoneId);
            activePhone = phoneId;
            seatTable(tableNo, partySize, now);
            saveTables();
            return TableEntry.NEW;
        }

        String owner = tablePhone.get(tableNo);
        if (owner == null) {
            return TableEntry.NEEDS_STAFF;
        }
        Instant until = lockedUntil.get(tableNo);
        if (until != null && now.isBefore(until)) {
            return TableEntry.LOCKED;
        }
        lockedUntil.remove(tableNo);
        if (!owner.equals(phoneId)) {
            int tries = wrongTries.merge(tableNo, 1, Integer::sum);
            if (tries >= MAX_WRONG_TRIES) {
                wrongTries.remove(tableNo);
                lockedUntil.put(tableNo, now.plus(WRONG_TRY_COOLDOWN));
                return TableEntry.LOCKED;
            }
            return TableEntry.WRONG;
        }
        wrongTries.remove(tableNo);
        if (!phoneId.equals(activePhone)) {
            // another customer was on screen: their table waits for them, then this customer's things come back
            Integer theirs = activePhone == null ? null : tableOfPhone(activePhone);
            if (theirs != null && sessions.containsKey(theirs) && (!workspaceEmpty() || hasActiveOrders(theirs))) {
                parked.put(theirs, snapshot());
            }
            resetCustomer();
        }
        Workspace saved = parked.remove(tableNo);
        if (saved != null) {
            restore(saved);
        }
        selectedTable = table;
        dineIn = true;
        activePhone = phoneId;
        TableSession session = sessions.get(tableNo);
        if (session != null) {
            pax = session.pax();
        }
        syncPlacedOrders();          // their orders from orders.json (also after the app was restarted)
        saveTables();
        fire(cartListeners);
        fire(orderListeners);
        return TableEntry.RESUMED;
    }

    /** Wrong numbers left before the table waits (for the customer message). */
    public int wrongTriesLeft(int tableNo) {
        return MAX_WRONG_TRIES - wrongTries.getOrDefault(tableNo, 0);
    }

    private Integer tableOfPhone(String phoneId) {
        for (Map.Entry<Integer, String> e : tablePhone.entrySet()) {
            if (e.getValue().equals(phoneId)) {
                return e.getKey();
            }
        }
        return null;
    }

    private boolean hasActiveOrders(int tableNo) {
        return ordersForTable(tableNo).stream().anyMatch(o -> !o.isCancelled());
    }

    private void forgetPhone(int tableNo) {
        tablePhone.remove(tableNo);
        wrongTries.remove(tableNo);
        lockedUntil.remove(tableNo);
    }

    private boolean workspaceEmpty() {
        return chatLog.isEmpty() && cartQty.isEmpty();
    }

    private Workspace snapshot() {
        return new Workspace(new ArrayList<>(chatLog), new java.util.IdentityHashMap<>(chatTimes),
                new ArrayList<>(quickReplies), new LinkedHashMap<>(cartQty), new LinkedHashMap<>(cartNotes),
                new LinkedHashSet<>(allergies), sessionId, awaitingAllergyCheck, allergyAnswered);
    }

    private void restore(Workspace w) {
        chatLog.clear();
        chatLog.addAll(w.chat());
        chatTimes.clear();
        chatTimes.putAll(w.times());
        quickReplies.clear();
        quickReplies.addAll(w.quick());
        cartQty.clear();
        cartQty.putAll(w.qty());
        cartNotes.clear();
        cartNotes.putAll(w.notes());
        allergies.clear();
        allergies.addAll(w.allergies());
        sessionId = w.sessionId();
        awaitingAllergyCheck = w.awaitingAllergy();
        allergyAnswered = w.allergyAnswered();
        cartVersion++;
    }

    /**
     * Customer "Log out". If their table has orders, the chat and cart wait for them under that
     * table until staff press "Clear table"; otherwise everything is cleared. The next customer
     * starts with a fresh chat and has to choose a table.
     */
    public void customerLogout() {
        parkIfLive();
        resetCustomer();
        selectedTable = null;
        dineIn = true;
        saveTables();
        fire(cartListeners);
        fire(orderListeners);
    }

    /**
     * Park whenever this table still has a live party (chat, cart or an active order), so the
     * customer who logged out by accident can come back by typing the same phone number.
     */
    private void parkIfLive() {
        if (selectedTable != null && sessions.containsKey(selectedTable.getNumber())
                && (!workspaceEmpty() || ordersForTable(selectedTable.getNumber()).stream()
                        .anyMatch(o -> !o.isCancelled()))) {
            parked.put(selectedTable.getNumber(), snapshot());
        }
    }

    /**
     * The app is closing: park the seated customer's table (as "Log out" does) and save every table to
     * runtime/table-sessions.json. Nothing on screen changes and no listener runs: the window is going away.
     */
    public void parkForShutdown() {
        parkIfLive();
        saveTables();
    }

    // ---- saved tables (runtime/table-sessions.json) -----------------------------------

    /** Loads the saved tables (busy tables and their parked chats) and saves to this file from now on. */
    public void installTableSessionsFile(TableSessionsFile file) {
        this.tableFile = file;
        if (file == null) {
            return;
        }
        for (TableSessionsFile.SavedTable saved : file.load()) {
            try {
                restoreSaved(saved);
            } catch (RuntimeException e) {
                System.err.println("Skipped saved table " + saved.tableNo() + ": " + e.getMessage());
            }
        }
        refreshTables();
    }

    private void saveTables() {
        if (tableFile != null) {
            tableFile.save(savedTables());
        }
    }

    /** Every seated party; a parked one also keeps its chat (User, Bot, OrderSent only), cart and allergies. */
    public List<TableSessionsFile.SavedTable> savedTables() {
        List<TableSessionsFile.SavedTable> out = new ArrayList<>();
        for (TableSession s : sessions.values()) {
            Workspace w = parked.get(s.tableNo());
            String phone = tablePhone.get(s.tableNo());          // the hash only, never the number
            if (w == null) {
                out.add(new TableSessionsFile.SavedTable(s.tableNo(), s.sessionNo(), s.pax(), s.seatedAt().toString(),
                        false, null, List.of(), false, List.of(), List.of(), phone));
                continue;
            }
            List<TableSessionsFile.SavedLine> cart = new ArrayList<>();
            for (Map.Entry<String, Integer> e : w.qty().entrySet()) {
                cart.add(new TableSessionsFile.SavedLine(e.getKey(), e.getValue(), w.notes().getOrDefault(e.getKey(), "")));
            }
            List<TableSessionsFile.SavedChat> chat = new ArrayList<>();
            for (ChatEntry entry : w.chat()) {
                Instant at = w.times().get(entry);
                String when = at == null ? null : at.toString();
                if (entry instanceof ChatEntry.User u) {
                    chat.add(new TableSessionsFile.SavedChat("User", u.text(), when));
                } else if (entry instanceof ChatEntry.Bot b) {
                    chat.add(new TableSessionsFile.SavedChat("Bot", b.markup(), when));
                } else if (entry instanceof ChatEntry.OrderSent o) {
                    chat.add(new TableSessionsFile.SavedChat("OrderSent", o.orderId(), when));
                }   // other cards (suggestions, cart pill, check card...) are rebuilt by the app, not saved
            }
            out.add(new TableSessionsFile.SavedTable(s.tableNo(), s.sessionNo(), s.pax(), s.seatedAt().toString(),
                    true, w.sessionId(), List.copyOf(w.allergies()), w.allergyAnswered(), cart, chat, phone));
        }
        return out;
    }

    /** Seats one saved party again and, if it was parked, keeps its chat until the same phone number comes back. */
    private void restoreSaved(TableSessionsFile.SavedTable saved) {
        int tableNo = saved.tableNo();
        if (findTable(tableNo).isEmpty() || sessions.containsKey(tableNo)) {
            return;                                   // table no longer in the floor plan, or already seated
        }
        Instant seatedAt = parseInstant(saved.seatedAt());
        int partySize = Math.max(MIN_PAX, saved.pax());
        sessions.put(tableNo, new TableSession(tableNo, saved.sessionNo(), partySize,
                seatedAt == null ? Instant.now() : seatedAt));
        lastSessionNo.merge(tableNo, saved.sessionNo(), Math::max);
        if (saved.phoneHash() != null && saved.phoneHash().startsWith("ph-")) {
            tablePhone.put(tableNo, saved.phoneHash());   // older files have no phone: staff must clear that table
        }
        if (!saved.parked() || saved.sessionId() == null || saved.sessionId().isBlank()) {
            return;
        }
        List<ChatEntry> chat = new ArrayList<>();
        Map<ChatEntry, Instant> times = new java.util.IdentityHashMap<>();
        for (TableSessionsFile.SavedChat c : saved.chat() == null ? List.<TableSessionsFile.SavedChat>of() : saved.chat()) {
            if (c == null || c.text() == null) {
                continue;
            }
            ChatEntry entry = switch (String.valueOf(c.kind())) {
                case "User" -> new ChatEntry.User(c.text());
                case "Bot" -> new ChatEntry.Bot(c.text());
                case "OrderSent" -> new ChatEntry.OrderSent(c.text());
                default -> null;
            };
            if (entry != null) {
                chat.add(entry);
                Instant at = parseInstant(c.at());
                if (at != null) {
                    times.put(entry, at);
                }
            }
        }
        Map<String, Integer> qty = new LinkedHashMap<>();
        Map<String, String> notes = new LinkedHashMap<>();
        for (TableSessionsFile.SavedLine l : saved.cart() == null ? List.<TableSessionsFile.SavedLine>of() : saved.cart()) {
            if (l != null && l.quantity() > 0 && findById(l.itemId()).isPresent()) {   // dish no longer on the menu: skip
                qty.merge(l.itemId(), l.quantity(), Integer::sum);
                if (l.note() != null && !l.note().isBlank()) {
                    notes.put(l.itemId(), l.note().trim());
                }
            }
        }
        Set<String> savedAllergies = new LinkedHashSet<>();
        for (String a : saved.allergies() == null ? List.<String>of() : saved.allergies()) {
            if (a != null && !a.isBlank()) {
                savedAllergies.add(a.toLowerCase(Locale.ROOT));
            }
        }
        // The allergy question and note chips are not saved, so the party is not waiting for an answer.
        parked.put(tableNo, new Workspace(chat, times, new ArrayList<>(), qty, notes, savedAllergies,
                saved.sessionId(), false, saved.allergyAnswered()));
        // Their orders from orders.json, so staff see what is still to pay for this table.
        syncOrdersOf(saved.sessionId(), partySize, savedAllergies, tableNo);
    }

    private static Instant parseInstant(String text) {
        try {
            return text == null ? null : Instant.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** True when a party that logged out still has its chat waiting at this table. */
    public boolean hasParkedChat(int tableNo) {
        return parked.containsKey(tableNo);
    }

    /** True for orders this customer sent (or old orders without an owner). */
    public boolean ownsOrder(SentOrder order) {
        return order.owner().isEmpty() || order.owner().equals(sessionId);
    }

    /** When this chat entry was shown. */
    public Optional<Instant> chatTime(ChatEntry entry) {
        return Optional.ofNullable(chatTimes.get(entry));
    }

    /** How long the answer {@code bot} took after the customer's message (empty if not a direct answer). */
    public Optional<Duration> replyDelay(ChatEntry bot) {
        Instant at = chatTimes.get(bot);
        if (at == null) {
            return Optional.empty();
        }
        int index = -1;
        for (int i = 0; i < chatLog.size(); i++) {
            if (chatLog.get(i) == bot) {
                index = i;
                break;
            }
        }
        for (int i = index - 1; i >= 0; i--) {
            ChatEntry before = chatLog.get(i);
            if (before instanceof ChatEntry.User) {
                Instant sent = chatTimes.get(before);
                return sent == null ? Optional.empty() : Optional.of(Duration.between(sent, at));
            }
            if (before instanceof ChatEntry.Bot) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /** Table number for labels; 0 when none is chosen. */
    public int getTableNo() {
        return selectedTable == null ? 0 : selectedTable.getNumber();
    }

    public int getPax() {
        return pax;
    }

    public void setPax(int pax) {
        if (pax < MIN_PAX || pax > maxPax()) {
            throw new IllegalArgumentException("pax must be between " + MIN_PAX + " and " + maxPax());
        }
        this.pax = pax;
    }

    /** Seats at the chosen table, or {@link #TAKEAWAY_MAX_PAX} for takeaway / no table. */
    public int maxPax() {
        if (!dineIn || selectedTable == null) {
            return TAKEAWAY_MAX_PAX;
        }
        return selectedTable.getSeats();
    }

    public int getOrdersAhead() {
        return gateway != null ? gateway.today(sessionId).ordersAhead() : ordersAhead;
    }

    private static String newSessionId() {
        return "customer-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Connects the UI to the real AI agent. */
    public void installAi(AiGateway aiGateway) {
        this.ai = aiGateway;
    }

    public boolean hasAi() {
        return ai != null;
    }

    public AiGateway ai() {
        return ai;
    }

    /** Connects the UI to the real structured-output extraction (B3). */
    public void installStructured(StructuredGateway structuredGateway) {
        this.structured = structuredGateway;
    }

    public boolean hasStructured() {
        return structured != null;
    }

    public StructuredGateway structured() {
        return structured;
    }
    /** Id of this customer's chat session (the real agent's memory id and order owner). */
    public String sessionId() {
        return sessionId;
    }

    /** Shows orders the AI placed (or cancelled) in chat as sent orders in the UI. */
    public void syncPlacedOrders() {
        if (syncOrdersOf(sessionId, pax, allergies, getTableNo())) {
            fire(orderListeners);
            fire(cartListeners);
        }
    }

    /** Adds the saved orders of one session that the UI does not know yet; true if anything changed. */
    private boolean syncOrdersOf(String owner, int partySize, Set<String> partyAllergies, int fallbackTable) {
        if (gateway == null) {
            return false;
        }
        boolean changed = false;
        for (OrderGateway.Placed p : gateway.ordersOf(owner)) {
            Optional<SentOrder> known = findSentOrder(p.id());
            if (known.isPresent()) {
                if (p.cancelled() && !known.get().isCancelled()) {
                    known.get().markCancelled();
                    changed = true;
                }
                continue;
            }
            List<CartLine> lines = new ArrayList<>();
            for (OrderGateway.Line l : p.lines()) {
                for (MenuItem m : menu) {
                    if (m.code().equalsIgnoreCase(l.code())) {
                        lines.add(new CartLine(m, l.quantity(), l.note()));
                        break;
                    }
                }
            }
            if (lines.isEmpty()) {
                continue;
            }
            if (p.dineIn() && p.tableNo() > 0 && sessions.get(p.tableNo()) == null) {
                seatTable(p.tableNo(), partySize, p.time());
            }
            OrderDraft draft = new OrderDraft(p.id(), p.dineIn(), p.dineIn() ? p.tableNo() : fallbackTable, partySize,
                    lines, Pricing.compute(lines, p.dineIn()), List.copyOf(partyAllergies));
            SentOrder sent = new SentOrder(draft, p.time(), CANCEL_WINDOW);
            sent.setOwner(owner);
            if (p.cancelled()) {
                sent.markCancelled();
            } else if (RealOrderGateway.STATUS_COMPLETED.equalsIgnoreCase(p.status())) {
                sent.markPaid("paid");                // staff took payment before the app restarted
            } else if (RealOrderGateway.STATUS_READY.equalsIgnoreCase(p.status())) {
                sent.advanceKitchenStatus();          // sent -> preparing
                sent.advanceKitchenStatus();          // preparing -> ready
            }
            sentOrders.add(sent);
            changed = true;
        }
        return changed;
    }

    /** Replaces the sample tables with the restaurant's real floor plan ({number, seats} pairs). */
    public void installFloorPlan(List<int[]> plan) {
        if (plan == null || plan.isEmpty()) {
            return;
        }
        tables.clear();
        for (int[] t : plan) {
            tables.add(new DiningTable(t[0], t[1], DiningTable.Status.FREE));
        }
        selectedTable = null;        // customers choose their own table
        refreshTables();
    }

    /** Connects the UI to the real orders. */
    public void installGateway(OrderGateway orderGateway) {
        this.gateway = orderGateway;
        refreshTables();
    }

    /** Marks a table busy when it has a seated party here or an open dine-in order in orders.json. */
    public void refreshTables() {
        Set<Integer> external = gateway != null ? gateway.today().occupiedTables() : Set.of();
        for (DiningTable t : tables) {
            boolean busy = sessions.containsKey(t.getNumber()) || external.contains(t.getNumber());
            t.setStatus(busy ? DiningTable.Status.OCCUPIED : DiningTable.Status.FREE);
        }
    }

    /** The most ordered items today (item counts only, no customer details); popular items fill any gap. */
    public List<MenuItem> todaysFavourites(int count) {
        List<MenuItem> result = new ArrayList<>();
        if (gateway != null) {
            gateway.today().itemCounts().entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .forEach(e -> {
                        for (MenuItem item : menu) {
                            if (item.code().equalsIgnoreCase(e.getKey()) && stockLeft(item) != 0
                                    && result.size() < count && !result.contains(item)) {
                                result.add(item);
                            }
                        }
                    });
        }
        for (MenuItem item : menu) {
            if (result.size() < count && item.popular() && stockLeft(item) != 0 && !result.contains(item)) {
                result.add(item);
            }
        }
        return result;
    }

    public void setOrdersAhead(int ordersAhead) {
        this.ordersAhead = Math.max(0, ordersAhead);
    }

    public boolean isOpenAt(LocalTime time) {
        return !time.isBefore(OPEN_TIME) && time.isBefore(CLOSE_TIME);
    }

    /** "Table 6 · 3 pax" or "Takeaway". */
    public String whereLabel() {
        return dineIn && selectedTable != null
                ? "Table " + selectedTable.getNumber() + " · " + pax + " pax"
                : "Takeaway";
    }

    // ---- language -----------------------------------------------------------------

    public Language getLanguage() {
        return language;
    }

    public void setLanguage(Language language) {
        if (language != null && language != this.language) {
            this.language = language;
            fire(languageListeners);
        }
    }

    // ---- menu ---------------------------------------------------------------------

    public List<MenuItem> getMenu() {
        return Collections.unmodifiableList(menu);
    }

    /** Swaps the sample data for real data (e.g. from JsonStore / menu.json). */
    public void replaceMenu(List<MenuItem> items) {
        menu.clear();
        menu.addAll(items);
        stockLimit.clear();                       // forget the sample stock numbers
        for (MenuItem item : items) {
            stockLimit.put(item.id(), item.stockLeft());
        }
        cartQty.keySet().removeIf(id -> findById(id).isEmpty());
        cartNotes.keySet().removeIf(id -> !cartQty.containsKey(id));
        cartChanged();
    }

    public Optional<MenuItem> findById(String id) {
        for (MenuItem item : menu) {
            if (item.id().equals(id)) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    /** Case-insensitive match on name or allergen; blank query returns everything. */
    public List<MenuItem> search(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return getMenu();
        }
        List<MenuItem> result = new ArrayList<>();
        for (MenuItem item : menu) {
            boolean nameHit = item.name().toLowerCase(Locale.ROOT).contains(q);
            boolean allergenHit = item.allergens().stream().anyMatch(a -> a.contains(q));
            if (nameHit || allergenHit) {
                result.add(item);
            }
        }
        return result;
    }

    /** Portions left after what is in the cart and in sent (not cancelled) orders; -1 = not tracked. */
    public int stockLeft(MenuItem item) {
        int limit = stockLimit.getOrDefault(item.id(), item.stockLeft());
        if (limit < 0) {
            return -1;
        }
        return Math.max(0, limit - portionsUsed(item));
    }

    /** Portions in the cart plus in sent, not cancelled orders. */
    public int portionsUsed(MenuItem item) {
        int used = cartQty.getOrDefault(item.id(), 0);
        for (SentOrder order : sentOrders) {
            if (!order.isCancelled()) {
                for (CartLine line : order.order().lines()) {
                    if (line.item().id().equals(item.id())) {
                        used += line.quantity();
                    }
                }
            }
        }
        return used;
    }

    // ---- stock (staff, frame 20) ------------------------------------------------------

    public boolean isUnlimited(MenuItem item) {
        return stockLimit.getOrDefault(item.id(), item.stockLeft()) < 0;
    }

    public void setUnlimited(MenuItem item) {
        stockLimit.put(item.id(), -1);
        stockChanged();
    }

    public void setSoldOut(MenuItem item) {
        stockLimit.put(item.id(), portionsUsed(item));
        stockChanged();
    }

    /** Sets how many portions are still available today (0 = sold out). */
    public void setRemaining(MenuItem item, int remaining) {
        if (remaining < 0) {
            throw new IllegalArgumentException("remaining must not be negative");
        }
        stockLimit.put(item.id(), portionsUsed(item) + remaining);
        stockChanged();
    }

    private void stockChanged() {
        cartVersion++;
        fire(cartListeners);
        fire(orderListeners);
    }

    /** "dairy · Only 4", "No allergens recorded", ... using live stock. */
    public String allergenLine(MenuItem item) {
        String base = item.allergens().isEmpty() ? "No allergens recorded" : String.join(" · ", item.allergens());
        int left = stockLeft(item);
        if (left == 0) {
            return base + " · Sold out";
        }
        return left > 0 && left <= MenuItem.LOW_STOCK ? base + " · Only " + left : base;
    }

    // ---- allergies ----------------------------------------------------------------

    public Set<String> getAllergies() {
        return Collections.unmodifiableSet(allergies);
    }

    public void setAllergies(Set<String> newAllergies) {
        allergies.clear();
        for (String a : newAllergies) {
            allergies.add(a.toLowerCase(Locale.ROOT));
        }
        fire(allergyListeners);
    }

    public void addAllergy(String allergen) {
        if (allergies.add(allergen.toLowerCase(Locale.ROOT))) {
            fire(allergyListeners);
        }
    }

    /** Allergens of {@code item} that the table said to avoid. */
    public List<String> conflicts(MenuItem item) {
        List<String> hits = new ArrayList<>();
        for (String a : item.allergens()) {
            if (allergies.contains(a)) {
                hits.add(a);
            }
        }
        return hits;
    }

    public boolean isSafe(MenuItem item) {
        return conflicts(item).isEmpty();
    }

    // ---- what the AI should know about taps in the app, and the "any request?" note ------

    private final List<String> aiHints = new ArrayList<>();
    private MenuItem pendingNoteItem;
    private boolean allergyAnswered;

    /** A short fact about something done in the app, passed to the AI with the customer's next message. */
    public void addAiHint(String hint) {
        aiHints.add(hint);
    }

    /** Returns and forgets the facts collected since the last message to the AI. */
    public List<String> drainAiHints() {
        List<String> copy = new ArrayList<>(aiHints);
        aiHints.clear();
        return copy;
    }

    /** The dish just added from the menu, waiting for an optional note (less sugar, no ice...). */
    public MenuItem pendingNoteItem() {
        return pendingNoteItem;
    }

    public void setPendingNoteItem(MenuItem item) {
        this.pendingNoteItem = item;
    }

    /** The table already answered the allergy question (an allergen, or "no allergies"). */
    public boolean allergiesKnown() {
        return allergyAnswered || !allergies.isEmpty();
    }

    public void setAllergyAnswered(boolean answered) {
        this.allergyAnswered = answered;
    }

    // ---- cart ---------------------------------------------------------------------

    /**
     * Adds {@code quantity} portions. Returns {@code false} (and changes nothing) when there
     * is not enough stock left.
     */
    /**
     * Tool first: asks the real quoteOrder tool whether these cart lines are allowed. Null = fine (or no real
     * tools installed); otherwise the house-rule message to show the customer.
     */
    public String toolRefusal(List<CartLine> lines) {
        return gateway == null ? null : gateway.checkWithTool(sessionId, lines, isDineIn());
    }

    public boolean addToCart(MenuItem item, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
        if (limitWarning(item, cartQty.getOrDefault(item.id(), 0) + quantity) != null) {
            return false;
        }
        int left = stockLeft(item);
        if (left >= 0 && quantity > left) {
            return false;
        }
        cartQty.merge(item.id(), quantity, Integer::sum);
        cartChanged();
        return true;
    }

    // ---- per-order limit (house rule K2: Teh Tarik cap in the weekday morning rush) -----------

    private int rushCap = -1;
    private int rushEndMinute;
    private java.util.function.Supplier<java.time.LocalDateTime> rushClock = java.time.LocalDateTime::now;

    /** Installs rule K2: at most {@code cap} Teh Tarik per order on weekdays before {@code endMinute}. */
    public void installRushHourCap(int cap, int endMinute, java.util.function.Supplier<java.time.LocalDateTime> now) {
        this.rushCap = cap;
        this.rushEndMinute = endMinute;
        this.rushClock = now;
    }

    /**
     * Null when {@code quantity} of this dish is fine for one order; otherwise the sentence to show.
     * This is a limit per order, not a stock level: the dish is never "sold out" because of it.
     */
    public String limitWarning(MenuItem item, int quantity) {
        if (rushCap < 0 || !"D01".equals(item.code()) || quantity <= rushCap) {
            return null;
        }
        java.time.LocalDateTime now = rushClock.get();
        boolean weekday = now.getDayOfWeek().getValue() <= 5;
        int minute = now.getHour() * 60 + now.getMinute();
        if (!weekday || minute >= rushEndMinute) {
            return null;
        }
        return "In the weekday morning rush (until " + String.format("%d:%02d", rushEndMinute / 60, rushEndMinute % 60)
                + ") one order can have at most " + rushCap + " " + item.name()
                + ". You can order more in a separate order, or after the rush.";
    }

    /** Sets the quantity of one line; 0 removes it. Returns {@code false} when stock is short. */
    public boolean setQuantity(MenuItem item, int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        if (limitWarning(item, quantity) != null) {
            return false;
        }
        int current = cartQty.getOrDefault(item.id(), 0);
        if (quantity > current) {
            int left = stockLeft(item);
            if (left >= 0 && quantity - current > left) {
                return false;
            }
        }
        if (quantity == 0) {
            cartQty.remove(item.id());
            cartNotes.remove(item.id());
        } else {
            cartQty.put(item.id(), quantity);
        }
        cartChanged();
        return true;
    }

    public void setNote(MenuItem item, String note) {
        if (!cartQty.containsKey(item.id())) {
            return;
        }
        String clean = note == null ? "" : note.trim();
        String old = cartNotes.getOrDefault(item.id(), "");
        if (!old.equals(clean)) {
            if (clean.isEmpty()) {
                cartNotes.remove(item.id());
            } else {
                cartNotes.put(item.id(), clean);
            }
            cartChanged();
        }
    }

    /** Reference of the newest quote the real tool saved for this customer ("" if none). */
    public String latestQuoteRef() {
        OrderGateway.QuoteSeen q = gateway == null ? null : gateway.latestQuote(sessionId);
        return q == null ? "" : q.ref();
    }

    /**
     * Shows the AI's newest quote in the app cart (the cart only DISPLAYS what the quoteOrder tool worked out),
     * so the customer can check it, edit it and press Confirm order. Returns true if the cart has items.
     */
    public boolean loadCartFromLatestQuote() {
        OrderGateway.QuoteSeen q = gateway == null ? null : gateway.latestQuote(sessionId);
        if (q == null || q.lines().isEmpty()) {
            return false;
        }
        Map<String, String> notesBefore = new LinkedHashMap<>(cartNotes);   // keep notes the quote left out
        clearCart();
        for (OrderGateway.Line line : q.lines()) {
            for (MenuItem item : getMenu()) {
                if (item.code().equalsIgnoreCase(line.code())) {
                    String note = !line.note().isBlank() ? line.note() : notesBefore.getOrDefault(item.id(), "");
                    if (addToCart(item, line.quantity()) && !note.isBlank()) {
                        setNote(item, note);
                    }
                    break;
                }
            }
        }
        return cartCount() > 0;
    }

    public void clearCart() {
        if (!cartQty.isEmpty()) {
            cartQty.clear();
            cartNotes.clear();
            cartChanged();
        }
    }

    public int cartQuantity(MenuItem item) {
        return cartQty.getOrDefault(item.id(), 0);
    }

    public int cartCount() {
        int count = 0;
        for (int qty : cartQty.values()) {
            count += qty;
        }
        return count;
    }

    public List<CartLine> cartLines() {
        List<CartLine> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> e : cartQty.entrySet()) {
            String note = cartNotes.getOrDefault(e.getKey(), "");
            findById(e.getKey()).ifPresent(item -> lines.add(new CartLine(item, e.getValue(), note)));
        }
        return lines;
    }

    public long cartSubtotalSen() {
        long total = 0;
        for (CartLine line : cartLines()) {
            total += line.lineTotalSen();
        }
        return total;
    }

    /** Increases on every cart change; used to tell whether a "Check your order" card is stale. */
    public int getCartVersion() {
        return cartVersion;
    }

    /** What would be sent right now (no order id yet). */
    public OrderDraft previewOrder() {
        List<CartLine> lines = cartLines();
        long subtotal = 0;
        for (CartLine line : lines) {
            subtotal += line.lineTotalSen();
        }
        return new OrderDraft("", dineIn, getTableNo(), pax, lines, Pricing.compute(lines, dineIn),
                List.copyOf(allergies));
    }

    // ---- sent orders --------------------------------------------------------------

    /**
     * Sends the cart to the kitchen and empties it. Order ids follow Figma:
     * dine in {@code T6-0001-001} = table 6, session 0001, order 001 (frame 10/11);
     * takeaway {@code TA-001} = the number that is called out (frame 12).
     */
    public SentOrder placeOrder(Instant now) {
        if (cartQty.isEmpty()) {
            throw new IllegalStateException("The order is empty");
        }
        if (dineIn && selectedTable == null) {
            throw new IllegalStateException("Choose a table before sending a dine-in order");
        }
        OrderDraft preview = previewOrder();
        if (preview.price().violatesRule()) {
            throw new IllegalStateException(preview.price().violation());
        }
        String id;
        if (gateway != null) {
            // Real order: saved through the same tools as the AI agent; the id is the real KO-nnnn.
            try {
                id = gateway.place(sessionId, preview.lines(), dineIn, getTableNo());
            } catch (Exception e) {
                String why = e.getMessage() == null ? e.toString() : e.getMessage();
                throw new IllegalStateException(why, e);
            }
            if (dineIn && sessions.get(selectedTable.getNumber()) == null) {
                seatTable(selectedTable.getNumber(), pax, now);
            }
        } else if (dineIn) {
            TableSession session = sessions.get(selectedTable.getNumber());
            if (session == null) {
                session = seatTable(selectedTable.getNumber(), pax, now);
            }
            id = session.nextOrderId();
        } else {
            takeawaySeq++;
            id = String.format("TA-%03d", takeawaySeq);
        }
        OrderDraft order = new OrderDraft(id, preview.dineIn(), preview.tableNo(), preview.pax(),
                preview.lines(), preview.price(), preview.allergies());
        SentOrder sent = new SentOrder(order, now, CANCEL_WINDOW);
        sent.setOwner(sessionId);
        sentOrders.add(sent);
        awaitingAllergyCheck = false;
        // After a takeaway add-on for a seated table, go back to dine in for the next order.
        if (!dineIn && selectedTable != null && sessions.containsKey(selectedTable.getNumber())) {
            dineIn = true;
        }
        cartQty.clear();
        cartNotes.clear();
        cartChanged();
        fire(orderListeners);
        return sent;
    }

    public void cancelOrder(String orderId, Instant now) {
        SentOrder order = findSentOrder(orderId)
                .orElseThrow(() -> new IllegalArgumentException("No order " + orderId));
        if (!order.canCancel(now)) {
            throw new IllegalStateException("Order " + orderId + " can no longer be cancelled");
        }
        if (gateway != null) {
            try {
                gateway.cancel(sessionId, orderId);      // the real 5-minute rule is checked here too
            } catch (Exception e) {
                throw new IllegalStateException(e.getMessage() == null ? e.toString() : e.getMessage(), e);
            }
        }
        order.cancel(now);
        fire(orderListeners);
        fire(cartListeners); // stock goes back on the menu
    }

    /** Staff cancels a customer's whole order so a correct one can be placed. */
    public void staffCancelOrder(String orderId) {
        if (!staffLoggedIn) {
            throw new IllegalStateException("Only staff can cancel an order for a customer");
        }
        SentOrder order = findSentOrder(orderId)
                .orElseThrow(() -> new IllegalArgumentException("No order " + orderId));
        if (order.isCancelled() || order.isPaid()) {
            throw new IllegalStateException("Order " + orderId + " cannot be cancelled (already cancelled or paid)");
        }
        if (gateway != null) {
            gateway.staffCancel(orderId);
        }
        order.staffCancel();
        fire(orderListeners);
        fire(cartListeners); // stock goes back on the menu
    }

    public List<SentOrder> getSentOrders() {
        return Collections.unmodifiableList(sentOrders);
    }

    public int sentCount() {
        return sentOrders.size();
    }

    public Optional<SentOrder> findSentOrder(String orderId) {
        for (SentOrder order : sentOrders) {
            if (order.id().equals(orderId)) {
                return Optional.of(order);
            }
        }
        return Optional.empty();
    }

    /** Which order the Receipt screen shows (set before navigating to Route.RECEIPT). */
    public void setReceiptOrderId(String orderId) {
        this.receiptOrderId = orderId;
    }

    public Optional<SentOrder> getReceiptOrder() {
        if (receiptOrderId != null) {
            Optional<SentOrder> chosen = findSentOrder(receiptOrderId);
            if (chosen.isPresent()) {
                return chosen;
            }
        }
        return sentOrders.isEmpty() ? Optional.empty() : Optional.of(sentOrders.get(sentOrders.size() - 1));
    }

    // ---- tables (staff, frames 15-16) ---------------------------------------------------

    /**
     * Seats a party (customer "Start ordering" on the seating screen). If the table is already
     * seated, the existing session is kept and only the party size is updated.
     */
    public TableSession seatTable(int tableNo, int partySize, Instant now) {
        TableSession session = sessions.get(tableNo);
        if (session == null) {
            int next = lastSessionNo.getOrDefault(tableNo, 0) + 1;
            lastSessionNo.put(tableNo, next);
            session = new TableSession(tableNo, next, partySize, now);
            sessions.put(tableNo, session);
            findTable(tableNo).ifPresent(t -> t.setStatus(DiningTable.Status.OCCUPIED));
        } else {
            session.setPax(partySize);
        }
        fire(orderListeners);
        return session;
    }

    public Optional<TableSession> getSession(int tableNo) {
        return Optional.ofNullable(sessions.get(tableNo));
    }

    public Optional<DiningTable> findTable(int tableNo) {
        for (DiningTable t : tables) {
            if (t.getNumber() == tableNo) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    /** Orders of the table's current session (newest last). */
    public List<SentOrder> ordersForTable(int tableNo) {
        List<SentOrder> result = new ArrayList<>();
        TableSession session = sessions.get(tableNo);
        if (session == null) {
            return result;
        }
        for (SentOrder o : sentOrders) {
            if (o.dineIn() && o.order().tableNo() == tableNo && !o.sentAt().isBefore(session.seatedAt())) {
                result.add(o);
            }
        }
        return result;
    }

    /** Takeaway orders placed by a party seated at this table (to be brought to the table); still being made. */
    public List<SentOrder> takeawayAtTable(int tableNo) {
        List<SentOrder> result = new ArrayList<>();
        TableSession session = sessions.get(tableNo);
        if (session == null) {
            return result;
        }
        for (SentOrder o : sentOrders) {
            if (!o.dineIn() && o.order().tableNo() == tableNo && !o.isCancelled()
                    && !o.sentAt().isBefore(session.seatedAt())) {
                result.add(o);
            }
        }
        return result;
    }

    /** Free / Seated / In kitchen / Unpaid / Paid (legend of frame 15). */
    public String tableStatus(int tableNo) {
        if (!sessions.containsKey(tableNo)) {
            // no party seated here, but an open order from orders.json keeps the table busy
            return findTable(tableNo).filter(t -> !t.isFree()).isPresent() ? "Seated" : "Free";
        }
        List<SentOrder> active = new ArrayList<>();
        for (SentOrder o : ordersForTable(tableNo)) {
            if (!o.isCancelled()) {
                active.add(o);
            }
        }
        for (SentOrder o : takeawayAtTable(tableNo)) {      // a takeaway for this table is also being made
            if (o.isInKitchen()) {
                return "In kitchen";
            }
        }
        if (active.isEmpty()) {
            return "Seated";
        }
        for (SentOrder o : active) {
            if (o.isInKitchen()) {
                return "In kitchen";
            }
        }
        for (SentOrder o : active) {
            if (!o.isPaid()) {
                return "Unpaid";
            }
        }
        return "Paid";
    }

    /** Amount still to collect for a table, in sen. */
    public long tableDueSen(int tableNo) {
        long due = 0;
        for (SentOrder o : ordersForTable(tableNo)) {
            if (!o.isCancelled() && !o.isPaid()) {
                due += o.order().price().totalSen();
            }
        }
        return due;
    }

    /**
     * Staff "Clear table": frees the table for the next party. Not allowed while something is
     * unpaid. If it is this device's table, the customer side starts fresh too.
     */
    public void clearTable(int tableNo) {
        if (!sessions.containsKey(tableNo)) {
            kayaJarsByBill.remove("T" + tableNo);
            parked.remove(tableNo);
            forgetPhone(tableNo);
            saveTables();
            if (gateway != null) {          // a table kept busy by an order from another screen
                gateway.completeTable(tableNo);
                refreshTables();
                fire(orderListeners);
            }
            return;
        }
        long due = tableDueSen(tableNo);
        if (due > 0) {
            throw new IllegalStateException("Table " + tableNo + " still has RM"
                    + (due / 100) + "." + String.format("%02d", due % 100) + " unpaid");
        }
        parked.remove(tableNo);                 // the party is gone: their chat goes with them
        sessions.remove(tableNo);
        forgetPhone(tableNo);                   // and the phone link: the next party starts fresh
        kayaJarsByBill.remove("T" + tableNo);   // (a cleared table has no unpaid bill, so normally none)
        saveTables();                           // and out of runtime/table-sessions.json
        if (gateway != null) {
            gateway.completeTable(tableNo);
        }
        findTable(tableNo).ifPresent(t -> t.setStatus(DiningTable.Status.FREE));
        refreshTables();
        if (dineIn && getTableNo() == tableNo) {
            resetCustomer();
        }
        fire(orderListeners);
        fire(cartListeners);
    }

    /** True once the customer's table has an order that is not cancelled: the table can no longer be changed. */
    public boolean isTableLocked() {
        if (selectedTable == null) {
            return false;
        }
        for (SentOrder o : ordersForTable(selectedTable.getNumber())) {
            if (!o.isCancelled()) {
                return true;
            }
        }
        return false;
    }

    /** Clears the customer-side conversation, cart and allergies (new party at this kiosk). */
    public void resetCustomer() {
        cartQty.clear();
        cartNotes.clear();
        allergies.clear();
        aiHints.clear();
        pendingNoteItem = null;
        allergyAnswered = false;
        chatLog.clear();
        chatTimes.clear();
        quickReplies.clear();
        awaitingAllergyCheck = false;
        sessionId = newSessionId();
        activePhone = null;                     // the next customer types their own number
        cartVersion++;
    }

    // ---- kitchen (staff) -------------------------------------------------------------

    /** "Start preparing" / "Mark ready". */
    public void advanceOrder(String orderId) {
        SentOrder order = findSentOrder(orderId)
                .orElseThrow(() -> new IllegalArgumentException("No order " + orderId));
        order.advanceKitchenStatus();
        if (gateway != null && order.status() == SentOrder.Status.READY) {
            gateway.ready(orderId);
        }
        fire(orderListeners);
    }

    // ---- bills and payments (staff, frames 18-19) -------------------------------------

    /** Unpaid, not cancelled orders: one bill per seated table, one per takeaway order. */
    public List<Bill> billsToCollect() {
        Map<String, List<SentOrder>> grouped = new LinkedHashMap<>();
        for (SentOrder o : sentOrders) {
            if (o.isCancelled() || o.isPaid()) {
                continue;
            }
            String key = o.dineIn() ? "T" + o.order().tableNo() : o.id();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
        }
        List<Bill> bills = new ArrayList<>();
        for (Map.Entry<String, List<SentOrder>> e : grouped.entrySet()) {
            SentOrder first = e.getValue().get(0);
            bills.add(new Bill(e.getKey(), first.dineIn(), first.order().tableNo(), first.order().pax(), e.getValue(),
                    kayaJarsByBill.getOrDefault(e.getKey(), 0)));
        }
        kayaJarsByBill.keySet().retainAll(grouped.keySet());   // jars of a bill that no longer exists are dropped
        return bills;
    }

    // ---- counter kaya jars (staff only; never the assistant: threat 4) ----------------

    /** Kaya jars staff added at the counter, by bill key ("T6" or a takeaway order id). Memory only. */
    private final Map<String, Integer> kayaJarsByBill = new LinkedHashMap<>();

    /**
     * Staff on the Payment screen: sets how many 300 g kaya jars are on this unpaid bill (0 removes them).
     * Only for a logged-in staff member, so no customer screen can ever add a jar. This is plain Java, NOT a
     * LangChain4j tool: the model cannot call it. Returns the bill with its new total.
     */
    public Bill setKayaJars(String billKey, int quantity) {
        if (!staffLoggedIn) {
            throw new IllegalStateException("Only staff can add kaya jars to a bill");
        }
        if (quantity < 0 || quantity > my.edu.taylors.ap.scenario.mine.CounterSale.MAX_JARS_PER_BILL) {
            throw new IllegalArgumentException("Kaya jars per bill must be between 0 and "
                    + my.edu.taylors.ap.scenario.mine.CounterSale.MAX_JARS_PER_BILL);
        }
        if (findBill(billKey).isEmpty()) {
            throw new IllegalStateException("This bill is already paid or no longer exists");
        }
        if (quantity == 0) {
            kayaJarsByBill.remove(billKey);
        } else {
            kayaJarsByBill.put(billKey, quantity);
        }
        Bill updated = findBill(billKey).orElseThrow();
        fire(orderListeners);
        return updated;
    }

    public Optional<Bill> findBill(String key) {
        for (Bill bill : billsToCollect()) {
            if (bill.key().equals(key)) {
                return Optional.of(bill);
            }
        }
        return Optional.empty();
    }

    /** Bill key of the order (for the "Pay" buttons). */
    public static String billKeyOf(SentOrder order) {
        return order.dineIn() ? "T" + order.order().tableNo() : order.id();
    }

    public void setSelectedBillKey(String key) {
        this.selectedBillKey = key;
    }

    public String getSelectedBillKey() {
        return selectedBillKey;
    }

    /**
     * Collects a bill. Cash must cover the total; card needs at least RM10.
     * Returns the payment with receipt number R-0001, R-0002, ...
     */
    public Payment payBill(String billKey, PaymentMethod method, long cashReceivedSen, Instant now) {
        Bill bill = findBill(billKey)
                .orElseThrow(() -> new IllegalStateException("This bill is already paid or no longer exists"));
        long total = bill.price().totalSen();
        if (method == PaymentMethod.CASH && cashReceivedSen < total) {
            throw new IllegalArgumentException("Cash received is less than the total");
        }
        if (method == PaymentMethod.CARD && total < PaymentMethod.CARD_MIN_SEN) {
            throw new IllegalArgumentException("Card payments need a total of at least RM10.00");
        }
        receiptSeq++;
        String receiptNo = String.format("R-%04d", receiptSeq);
        for (SentOrder o : bill.orders()) {
            o.markPaid(receiptNo);
            if (gateway != null) {
                gateway.complete(o.id());
            }
        }
        long cash = method == PaymentMethod.CASH ? cashReceivedSen : 0;
        long change = method == PaymentMethod.CASH ? cashReceivedSen - total : 0;
        Payment payment = new Payment(receiptNo, bill.title(), bill.orderIds(), method, total, cash, change, now,
                bill.kayaJars(), bill.jars().totalSen());
        kayaJarsByBill.remove(billKey);        // paid: the next party at this table starts with no jars
        payments.add(payment);
        fire(orderListeners);
        return payment;
    }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }

    // ---- dashboard numbers (frame 15 KPI row) ----------------------------------------

    public int tablesInUse() {
        return sessions.size();
    }

    public int guestsSeated() {
        int n = 0;
        for (TableSession s : sessions.values()) {
            n += s.pax();
        }
        return n;
    }

    public int ordersInKitchen() {
        int n = 0;
        for (SentOrder o : sentOrders) {
            if (o.isInKitchen()) {
                n++;
            }
        }
        return n;
    }

    /** Takeaway orders not cancelled and not yet paid. */
    public int takeawayOpen() {
        int n = 0;
        for (SentOrder o : sentOrders) {
            if (!o.dineIn() && !o.isCancelled() && !o.isPaid()) {
                n++;
            }
        }
        return n;
    }

    public long unpaidSen() {
        long sum = 0;
        for (SentOrder o : sentOrders) {
            if (!o.isCancelled() && !o.isPaid()) {
                sum += o.order().price().totalSen();
            }
        }
        return sum;
    }

    public long paidTodaySen() {
        long sum = 0;
        for (Payment p : payments) {
            sum += p.amountSen();
        }
        return sum;
    }

    /** Not cancelled and (still in the kitchen or not yet paid) – "Ongoing" filter / sidebar badge. */
    public int ongoingCount() {
        int n = 0;
        for (SentOrder o : sentOrders) {
            if (!o.isCancelled() && (o.isInKitchen() || !o.isPaid())) {
                n++;
            }
        }
        return n;
    }

    // ---- staff login (frame 14) -------------------------------------------------------

    public boolean isStaffLoggedIn() {
        return staffLoggedIn;
    }

    public void setStaffLoggedIn(boolean loggedIn) {
        this.staffLoggedIn = loggedIn;
    }

    // ---- chat ---------------------------------------------------------------------

    public List<ChatEntry> getChatLog() {
        return Collections.unmodifiableList(chatLog);
    }

    public void appendChat(ChatEntry entry) {
        chatLog.add(entry);
        chatTimes.put(entry, Instant.now());
        for (Consumer<ChatEntry> l : List.copyOf(chatListeners)) {
            l.accept(entry);
        }
    }

    public List<String> getQuickReplies() {
        return Collections.unmodifiableList(quickReplies);
    }

    public void setQuickReplies(List<String> replies) {
        quickReplies.clear();
        quickReplies.addAll(replies);
        fire(quickReplyListeners);
    }

    public boolean isAwaitingAllergyCheck() {
        return awaitingAllergyCheck;
    }

    public void setAwaitingAllergyCheck(boolean awaiting) {
        this.awaitingAllergyCheck = awaiting;
    }

    // ---- listeners ----------------------------------------------------------------

    public void addCartListener(Runnable listener) {
        cartListeners.add(listener);
    }

    public void addAllergyListener(Runnable listener) {
        allergyListeners.add(listener);
    }

    public void addLanguageListener(Runnable listener) {
        languageListeners.add(listener);
    }

    public void addOrderListener(Runnable listener) {
        orderListeners.add(listener);
    }

    public void addQuickReplyListener(Runnable listener) {
        quickReplyListeners.add(listener);
    }

    public void addChatListener(Consumer<ChatEntry> listener) {
        chatListeners.add(listener);
    }

    public void clearScreenListeners() {
        cartListeners.clear();
        allergyListeners.clear();
        languageListeners.clear();
        orderListeners.clear();
        quickReplyListeners.clear();
        chatListeners.clear();
    }

    private void cartChanged() {
        cartVersion++;
        fire(cartListeners);
    }

    private static void fire(List<Runnable> listeners) {
        for (Runnable r : List.copyOf(listeners)) {
            r.run();
        }
    }

    private my.edu.taylors.ap.trace.TraceLogger trace;

    public void installTrace(my.edu.taylors.ap.trace.TraceLogger traceLogger) {
        this.trace = traceLogger;
    }

    public boolean hasTrace() {
        return trace != null;
    }

    public my.edu.taylors.ap.trace.TraceLogger trace() {
        return trace;
    }
}
