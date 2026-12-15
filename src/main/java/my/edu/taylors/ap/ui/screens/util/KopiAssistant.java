// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.util;

import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import my.edu.taylors.ap.ui.screens.model.CartLine;
import my.edu.taylors.ap.ui.screens.model.ChatEntry;
import my.edu.taylors.ap.ui.screens.model.MenuItem;
import my.edu.taylors.ap.ui.screens.model.SampleMenu;
import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.state.AppState;

/**
 * Rule-based stand-in for LYS Kopi AI that produces the Figma chat flow (frames 5–10):
 * recommend → order by text → confirm → allergy check → check order → send → cancel.
 *
 * In the group project, replace the body of {@link #reply(String)} with the agent call and map
 * its tool results (searchMenu, getAllergens, ...) onto the same {@link ChatEntry} types.
 * This class never touches JavaFX, so it can be unit tested.
 */
public final class KopiAssistant {

    /** Bot answer: the chat entries to append and the quick replies to show next ({@code null} = keep). */
    public record Reply(List<ChatEntry> entries, List<String> quickReplies) {
        public Reply {
            entries = List.copyOf(entries);
            quickReplies = quickReplies == null ? null : List.copyOf(quickReplies);
        }

        /** Items this reply added to the order (for tests). */
        public Map<String, Integer> addedItems() {
            Map<String, Integer> added = new LinkedHashMap<>();
            for (ChatEntry e : entries) {
                if (e instanceof ChatEntry.OrderPill pill) {
                    for (CartLine line : pill.lines()) {
                        added.put(line.item().id(), line.quantity());
                    }
                }
            }
            return added;
        }

        public String botText() {
            StringBuilder sb = new StringBuilder();
            for (ChatEntry e : entries) {
                if (e instanceof ChatEntry.Bot bot) {
                    sb.append(bot.markup()).append(' ');
                }
            }
            return sb.toString().trim();
        }
    }

    /** Quick replies from Figma, per stage of the conversation. */
    public static final List<String> QUICK_DEFAULT =
            List.of("🍽 Recommend", "🧋 Teh tarik + roti", "🥜 Allergy");
    public static final List<String> QUICK_AFTER_RECOMMEND =
            List.of("Something cold", "Something filling", "Not too sweet");
    public static final List<String> QUICK_AFTER_ORDER =
            List.of("✅ Confirm order", "🥤 Add a drink");
    public static final List<String> QUICK_AFTER_SEND =
            List.of("🥤 Add a drink", "🍰 Dessert", "👍 That's all");

    /** Quick reply that the UI handles itself (navigates to the menu). */
    public static final String SEE_MENU = "See menu";
    public static final String NO_ALLERGIES = "No allergies 👍";

    /** House rule K5: we never say a dish is safe; our data can be incomplete, staff must confirm. */
    private static final String STAFF_NOTE = "Our allergen data may be incomplete, so please confirm with our staff.";

    /** Tool names shown in the "used 3 tools" chip – the group's agent tools. */
    private static final List<String> TOOLS_RECOMMEND = List.of("searchMenu", "getAllergens", "getPopularItems");
    private static final List<String> TOOLS_ORDER = List.of("searchMenu", "getAllergens", "addToOrder");
    private static final List<String> TOOLS_SEND = List.of("priceOrder", "sendToKitchen");

    /** "i want", "can i have", "give me"... at the start of an order phrase. */
    private static final Pattern FILLER = Pattern.compile(
            "^((hi|hello|hey|yes|yeah|ya|ok|okay|then|also|so|oh)[ ,]+)?(i want|i wanna|i would like|i'd like|i'll have|i will have|can i have|can i get|"
                    + "could i have|may i have|give me|get me|let me have|order|add)(\\s+to\\s+(my\\s+)?(cart|order))?\\s+");
    private static final Pattern TAKEAWAY_WORDS =
            Pattern.compile("\\b(take ?away|take ?out|tapau|bungkus|to go)\\b");
    private static final Pattern DINE_WORDS =
            Pattern.compile("\\b(dine ?in|eat here|eating here|makan sini)\\b");
    private static final Pattern LEADING_QTY =
            Pattern.compile("^(\\d{1,2}|one|two|three|four|five)\\s*(x\\s*)?(.*)$");
    /** Order notes recognised after a dish name. */
    private static final List<String> MODIFIERS = List.of(
            "less sugar", "less sweet", "no sugar", "kurang manis", "extra sugar", "less ice", "no ice",
            "more ice", "extra hot", "less spicy", "extra spicy", "no egg", "kosong");
    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        ALIASES.put("roti", "roti-canai");
        ALIASES.put("ckt", "char-kuey-teow");
        ALIASES.put("kuey teow", "char-kuey-teow");
        ALIASES.put("milo", "milo-ais");
        ALIASES.put("nasi lemak", "nasi-lemak");
        ALIASES.put("pisang", "pisang-goreng");
        ALIASES.put("kopi", "kopi-o");
        ALIASES.put("kaya", "kaya-toast");
        ALIASES.put("teh", "teh-tarik");
    }

    private final AppState state;
    private final Random random;

    public KopiAssistant(AppState state) {
        this(state, new Random());
    }

    public KopiAssistant(AppState state, Random random) {
        this.state = state;
        this.random = random;
    }

    // ---- conversation -------------------------------------------------------------

    public Reply reply(String message) {
        String text = message == null ? "" : message.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            return bot("Type what you feel like, or tap one of the suggestions.", null);
        }

        // A tap on "Less sugar", "No ice"... after adding a dish from the menu.
        Reply noteAnswer = noteReply(text);
        if (noteAnswer != null) {
            return noteAnswer;
        }

        // Frame 8 → 9: answer to "does anyone have a food allergy?"
        if (state.isAwaitingAllergyCheck()) {
            Reply answer = answerAllergyCheck(text);
            if (answer != null) {
                return answer;
            }
        }

        if (text.equals("send") && state.cartCount() == 0) {
            return bot("There's nothing to send – your order is empty.", QUICK_DEFAULT);
        }
        if (text.equals("confirm order") || text.equals("confirm") || text.startsWith("confirm my order")) {
            return askAllergiesBeforeSending();
        }
        if (text.startsWith("tell me about ")) {
            return describe(text.substring("tell me about ".length()));
        }
        if (text.contains("promo") || text.contains("promotion") || text.contains("discount")) {
            return bot("There are no promotions loaded in this preview yet. They will come from "
                    + "the menu data in the full app.", null);
        }
        if (isClosingText(text)) {
            String where = state.isDineIn() && state.getTableNo() > 0
                    ? "We'll bring it to **Table " + state.getTableNo() + "** as soon as it's ready."
                    : "We'll call your order number when it's ready for pickup.";
            return bot(state.sentCount() > 0
                    ? "Thank you for ordering with **Lee Yi San Kopitiam**! ☕ " + where
                            + " Just message me if you'd like anything else. Enjoy your meal!"
                    : "No problem! Just tell me when you'd like to order something. ☕", QUICK_DEFAULT);
        }
        if ((text.contains("dhal") || text.contains("kari")) && state.cartQuantity(roti()) > 0) {
            String curry = text.contains("dhal") ? "dhal" : "kari";
            state.setNote(roti(), "with " + curry);
            return new Reply(List.of(
                    new ChatEntry.Bot("Roti Canai with **" + curry + "** – noted."),
                    pill()), QUICK_AFTER_ORDER);
        }

        List<String> learned = learnAllergies(text);

        // "3 milo ais take away", "dine in please": remember how they want to eat.
        boolean wantsTakeaway = TAKEAWAY_WORDS.matcher(text).find();
        boolean wantsDineIn = DINE_WORDS.matcher(text).find();
        if (wantsTakeaway || wantsDineIn) {
            state.setDineIn(!wantsTakeaway);
        }

        Map<MenuItem, ParsedLine> order = parseOrder(text);
        if (!order.isEmpty()) {
            return addOrder(order, learned);
        }
        if (isServiceModeText(text)) {
            state.addAiHint("the customer chose " + (wantsTakeaway ? "takeaway" : "dine in") + " in the app");
            return bot("Okay, " + (wantsTakeaway ? "takeaway" : "dine in")
                    + "! What would you like to order?", QUICK_DEFAULT);
        }

        if (text.startsWith("no allerg")) {
            state.setAllergyAnswered(true);
            return bot("Noted – no allergies for your table. If that changes, please tell our staff.", null);
        }
        if (text.contains("allerg") && learned.isEmpty()) {
            return new Reply(List.of(
                    new ChatEntry.Bot("Sure – which of these should I avoid for your table?"),
                    new ChatEntry.AllergyQuestion(allergyOptions(), false)), null);
        }
        if (text.contains("drink")) {
            return suggest("Something to drink? Here are our drinks:", "drink");
        }
        if (text.contains("dessert") || (text.contains("sweet") && !text.contains("not too sweet"))) {
            return suggest(prefix(learned) + "Something sweet:", "sweet");
        }
        if (text.contains("not too sweet")) {
            return suggest(prefix(learned) + "Not too sweet then:", "-sweet");
        }
        if (text.contains("cold")) {
            return suggest(prefix(learned) + "Cool down with these:", "cold");
        }
        if (text.contains("filling") || text.contains("hungry")) {
            return suggest(prefix(learned) + "These will fill you up:", "hungry");
        }
        if (text.contains("energy")) {
            return suggest(prefix(learned) + "A pick-me-up:", "energy");
        }
        if (text.contains("light")) {
            return suggest(prefix(learned) + "Something light:", "light");
        }
        if (text.contains("recommend") || text.contains("suggest") || !learned.isEmpty()) {
            return recommendFavourites(prefix(learned));
        }
        return bot("I can recommend dishes, check allergies or take your order. Try "
                + "\"what do you recommend for me?\" or \"2 teh tarik less sugar and 1 roti canai\".", null);
    }

    /** Frame 5: favourites + "KOPI AI SUGGESTS" cards. */
    private Reply recommendFavourites(String prefix) {
        List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (MenuItem pick : state.todaysFavourites(3)) {
            java.util.Optional.of(pick).filter(state::isSafe).ifPresent(item -> {
                ids.add(item.id());
                // Figma: "Our favourites: Teh Tarik, crispy Roti Canai and Pisang Goreng."
                names.add((item.id().equals("roti-canai") ? "crispy " : "") + "**" + item.name() + "**");
            });
        }
        if (ids.isEmpty()) {
            return suggest(prefix + "Our usual favourites list an allergen you're avoiding. These don't list it in our data (" + STAFF_NOTE + "):", null);
        }
        String list = names.size() == 1 ? names.get(0)
                : String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
        return new Reply(List.of(
                new ChatEntry.Tools(TOOLS_RECOMMEND),
                new ChatEntry.Bot(prefix + "Our favourites: " + list + ". Do you feel like something cold or hot?"),
                new ChatEntry.Suggestions(ids)), QUICK_AFTER_RECOMMEND);
    }

    /** Suggestions by tag; a tag starting with "-" excludes it; {@code null} = any safe item. */
    private Reply suggest(String intro, String tag) {
        List<String> ids = new ArrayList<>();
        for (MenuItem item : state.getMenu()) {
            boolean tagOk = tag == null
                    || (tag.startsWith("-") ? !item.hasTag(tag.substring(1)) : item.hasTag(tag));
            if (tagOk && state.isSafe(item) && state.stockLeft(item) != 0) {
                ids.add(item.id());
            }
        }
        if (ids.isEmpty()) {
            return bot("I can't find a dish for that without the allergens you're avoiding. "
                    + "Try another mood or change your allergies. " + STAFF_NOTE, null);
        }
        return new Reply(List.of(
                new ChatEntry.Tools(TOOLS_RECOMMEND),
                new ChatEntry.Bot(intro),
                new ChatEntry.Suggestions(ids.subList(0, Math.min(3, ids.size())))), QUICK_AFTER_RECOMMEND);
    }

    /** Frame 6: "2 teh tarik less sugar and 1 roti canai" → added + order pill. */
    private Reply addOrder(Map<MenuItem, ParsedLine> order, List<String> learned) {
        List<String> added = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<MenuItem, ParsedLine> e : order.entrySet()) {
            MenuItem item = e.getKey();
            ParsedLine parsed = e.getValue();
            String limit = state.limitWarning(item, state.cartQuantity(item) + parsed.quantity);
            if (limit != null) {
                problems.add(limit.replaceAll("\\.$", ""));
                continue;
            }
            if (!state.addToCart(item, parsed.quantity)) {
                int left = Math.max(0, state.stockLeft(item));
                problems.add(left == 0 ? item.name() + " is sold out"
                        : "only " + left + " " + item.name() + " left");
                continue;
            }
            if (!parsed.note.isEmpty()) {
                state.setNote(item, parsed.note);
            }
            state.addAiHint("the customer typed an order and the app added " + parsed.quantity + " x " + item.name());
            added.add(parsed.quantity + " " + item.name() + (parsed.note.isEmpty() ? "" : " " + parsed.note));
            List<String> hits = state.conflicts(item);
            if (!hits.isEmpty()) {
                problems.add(item.name() + " has " + String.join(", ", hits) + ", which you're avoiding");
            }
        }
        List<ChatEntry> entries = new ArrayList<>();
        entries.add(new ChatEntry.Tools(TOOLS_ORDER));
        if (added.isEmpty()) {
            entries.add(new ChatEntry.Bot("Sorry – " + String.join("; ", problems) + "."));
            return new Reply(entries, null);
        }
        StringBuilder text = new StringBuilder(prefix(learned)).append("Done! ").append(joinAnd(added))
                .append(state.isDineIn() ? ", dine in." : ", takeaway.");
        if (order.containsKey(roti()) && state.cartQuantity(roti()) > 0) {
            text.append(" Roti with **dhal** or **kari** curry?");
        }
        if (!problems.isEmpty()) {
            text.append(" ⚠ Heads up: ").append(String.join("; ", problems)).append('.');
        }
        entries.add(new ChatEntry.Bot(text.toString()));
        MenuItem lastAdded = null;
        for (MenuItem candidate : order.keySet()) {
            if (state.cartQuantity(candidate) > 0) {
                lastAdded = candidate;
            }
        }
        if (lastAdded == null) {
            entries.add(pill());
            return new Reply(entries, QUICK_AFTER_ORDER);
        }
        state.setPendingNoteItem(lastAdded);          // optional: a tap on a chip adds the note
        entries.add(new ChatEntry.Bot(adjustAsk(lastAdded)));
        entries.add(pill());                          // cart card goes last so it never splits the two messages
        return new Reply(entries, adjustChips(lastAdded));
    }

    /** "i want take away" / "dine in please": only says how they want to eat, no dish. */
    public boolean isServiceModeText(String text) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        return !t.isEmpty() && !t.contains("?") && t.split("\\s+").length <= 6
                && (TAKEAWAY_WORDS.matcher(t).find() || DINE_WORDS.matcher(t).find())
                && parseOrder(t).isEmpty();
    }

    /** True when the typed text is a plain order ("i want 5 milo ais and 2 kaya") that the app can add itself. */
    /** "That's all", "nothing else": the app thanks the customer itself (the AI used to re-list the order wrongly). */
    public boolean isClosingText(String text) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replaceAll("^[^a-z]+", "")
                .replaceAll("[.!]+$", "").replace("’", "'");
        return t.equals("that's all") || t.equals("thats all") || t.equals("nothing else");
    }

    public boolean isOrderText(String text) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        return !t.isEmpty() && !t.contains("?") && !parseOrder(t).isEmpty();
    }

    /** Frame 8: "Before I send it: does anyone have a food allergy?" */
    private Reply askAllergiesBeforeSending() {
        if (state.cartCount() == 0) {
            return bot("Your order is empty – tell me what you'd like first.", QUICK_DEFAULT);
        }
        if (state.allergiesKnown()) {
            return checkWithKnownAllergies();
        }
        state.setAwaitingAllergyCheck(true);
        return new Reply(List.of(
                new ChatEntry.Bot("Before I send it: does anyone have a food allergy?"),
                new ChatEntry.AllergyQuestion(allergyOptions(), true)), null);
    }

    /** Frame 9: answer → "Check your order ✨" card. Returns null if the text is not an answer. */
    private Reply answerAllergyCheck(String text) {
        boolean none = text.startsWith("no allerg") || text.equals("none") || text.equals("no");
        String allergen = null;
        for (String a : AppState.KNOWN_ALLERGENS) {
            if (text.equals(a) || text.equals(a + "s") || text.equals(a + " allergy")) {
                allergen = a;
            }
        }
        if (!none && allergen == null) {
            return null;
        }
        state.setAwaitingAllergyCheck(false);
        state.setAllergyAnswered(true);
        if (state.previewOrder().price().violatesRule()) {
            return bot("I can't send this order yet. " + state.previewOrder().price().violation()
                    + " Please change your order.", QUICK_DEFAULT);
        }
        List<ChatEntry> entries = new ArrayList<>();
        if (allergen != null) {
            state.addAllergy(allergen);
            List<String> hit = new ArrayList<>();
            for (CartLine line : state.cartLines()) {
                if (line.item().allergens().contains(allergen)) {
                    hit.add(line.item().name());
                }
            }
            entries.add(new ChatEntry.Bot(hit.isEmpty()
                    ? "Noted – our data doesn't list **" + allergen + "** in your order. " + STAFF_NOTE
                    : "⚠ " + joinAnd(hit) + " " + (hit.size() == 1 ? "contains" : "contain") + " **" + allergen
                    + "**. Tap Edit to change it, or send it if that's fine. " + STAFF_NOTE));
        }
        boolean clash = false;
        for (CartLine line : state.cartLines()) {
            if (!state.conflicts(line.item()).isEmpty()) {
                clash = true;
            }
        }
        if (!clash) {
            // they answered the allergy question and nothing in the order clashes: send it now (no second tap)
            if (none) {
                entries.add(new ChatEntry.Bot("Thanks – no allergies noted. " + STAFF_NOTE));
            }
            Reply sent = sendToKitchen(Instant.now());
            entries.addAll(sent.entries());
            return new Reply(entries, sent.quickReplies());
        }
        entries.add(checkCard());          // a dish lists an allergen they avoid: they decide with Edit / Send
        return new Reply(entries, QUICK_AFTER_ORDER);
    }

    /** Frame 10: "Send to kitchen". */
    public Reply sendToKitchen(Instant now) {
        if (state.cartCount() == 0) {
            return bot("There's nothing to send – your order is empty.", QUICK_DEFAULT);
        }
        if (state.isDineIn() && state.getSelectedTable().isEmpty()) {
            return bot("Please choose your table first (🍴 Change table on the Order page).", null);
        }
        if (state.previewOrder().price().violatesRule()) {
            return bot(state.previewOrder().price().violation() + " Please change your order.", null);
        }
        String promo = PromoBar.sentNote(state.previewOrder().price().subtotalSen());
        SentOrder sent;
        try {
            sent = state.placeOrder(now);
        } catch (IllegalStateException e) {
            return bot("I couldn't send the order. " + e.getMessage(), null);
        }
        return new Reply(List.of(
                new ChatEntry.Tools(TOOLS_SEND),
                new ChatEntry.OrderSent(sent.id()),
                new ChatEntry.Bot("Done! Order **" + sent.id() + "** is in the kitchen." + promo
                        + " You can cancel within " + AppState.CANCEL_WINDOW.toMinutes()
                        + " minutes. If anyone has a food allergy, please tell our staff. Anything else?")),
                QUICK_AFTER_SEND);
    }

    public Reply cancelOrder(String orderId, Instant now) {
        SentOrder order = state.findSentOrder(orderId).orElse(null);
        if (order == null || !order.canCancel(now)) {
            return bot("Sorry, order **" + orderId + "** can't be cancelled any more – please ask our staff.", null);
        }
        try {
            state.cancelOrder(orderId, now);
        } catch (IllegalStateException e) {
            return bot("Sorry, I couldn't cancel **" + orderId + "**: " + e.getMessage() + " Please ask our staff.", null);
        }
        return bot("Order **" + orderId + "** is cancelled. Nothing will be charged for it.", QUICK_DEFAULT);
    }

    /** The table already told us about allergies, so the question is skipped and the check card shows at once. */
    private Reply checkWithKnownAllergies() {
        if (state.previewOrder().price().violatesRule()) {
            return bot("I can't send this order yet. " + state.previewOrder().price().violation()
                    + " Please change your order.", QUICK_DEFAULT);
        }
        List<String> hit = new ArrayList<>();
        List<String> found = new ArrayList<>();
        for (CartLine line : state.cartLines()) {
            List<String> conflicts = state.conflicts(line.item());
            if (!conflicts.isEmpty()) {
                hit.add(line.item().name());
                for (String c : conflicts) {
                    if (!found.contains(c)) {
                        found.add(c);
                    }
                }
            }
        }
        String text;
        if (state.getAllergies().isEmpty()) {
            text = "Using your answer from earlier: no allergies for your table. " + STAFF_NOTE;
        } else if (hit.isEmpty()) {
            text = "Using the allergies you told me earlier (**" + String.join(", ", state.getAllergies())
                    + "**). Our data doesn't list them in your order. " + STAFF_NOTE;
        } else {
            text = "⚠ " + joinAnd(hit) + " " + (hit.size() == 1 ? "contains" : "contain") + " **"
                    + String.join(", ", found) + "**, which your table avoids. Tap Edit to change it, or send it"
                    + " if that's fine. " + STAFF_NOTE;
        }
        return new Reply(List.of(new ChatEntry.Bot(text), checkCard()), QUICK_AFTER_ORDER);
    }

    private static final List<String> DRINK_NOTES =
            List.of("Less sugar", "No sugar", "Less ice", "No ice", "Hot please");
    private static final List<String> FOOD_NOTES =
            List.of("Less spicy", "Extra spicy", "No chilli", "Less salty");
    private static final String NO_REQUEST = "No request";
    /**
     * Extra kaya served with the bread dishes: only a free kitchen NOTE on that line (no menu code, no price).
     * It is not a kaya jar (counter only, faq.md / threat 4) and the chip is handled by the app, never the AI.
     */
    public static final String KAYA_SIDE = "Kaya on the side";
    /** Kaya Toast, Steamed Kaya Butter Bread and Roti Canai. */
    static final List<String> KAYA_SIDE_CODES = List.of("K01", "K02", "F03");

    static boolean offersKayaSide(MenuItem item) {
        return item != null && KAYA_SIDE_CODES.contains(item.code());
    }

    /** True when {@code text} is one of the "any request?" buttons and a dish is waiting for its note. */
    public boolean isNoteChip(String text) {
        if (state.pendingNoteItem() == null || text == null) {
            return false;
        }
        String t = text.trim();
        return t.equalsIgnoreCase(NO_REQUEST) || DRINK_NOTES.stream().anyMatch(t::equalsIgnoreCase)
                || FOOD_NOTES.stream().anyMatch(t::equalsIgnoreCase)
                || (t.equalsIgnoreCase(KAYA_SIDE) && offersKayaSide(state.pendingNoteItem()));
    }

    /** Friendly, optional: "Tell me if you want anything adjusted, like less sugar or less ice." */
    private static String adjustAsk(MenuItem item) {
        boolean drink = item.tags().contains("drink");
        return "Tell me if you'd like anything adjusted for **" + item.name() + "**, like "
                + (drink ? "less sweet, less sugar or less ice"
                        : offersKayaSide(item) ? "kaya on the side" : "less spicy or no chilli")
                + ". Tap below or just type it.";
    }

    /** Adjustment chips for the dish plus "Confirm order" (nothing has to be picked). */
    private static List<String> adjustChips(MenuItem item) {
        List<String> chips = new ArrayList<>(item.tags().contains("drink") ? DRINK_NOTES : FOOD_NOTES);
        if (offersKayaSide(item)) {
            chips.add(0, KAYA_SIDE);
        }
        chips.add("✅ Confirm order");
        return chips;
    }

    /** Applies a note button to the dish that was just added; null when the text is not such a button. */
    private Reply noteReply(String text) {
        MenuItem item = state.pendingNoteItem();
        if (item == null) {
            return null;
        }
        if (text.equals(NO_REQUEST.toLowerCase(Locale.ROOT))) {
            state.setPendingNoteItem(null);
            return new Reply(List.of(
                    new ChatEntry.Bot("Okay, **" + item.name() + "** with no special request."),
                    pill()), QUICK_AFTER_ORDER);
        }
        List<String> all = new ArrayList<>(DRINK_NOTES);
        all.addAll(FOOD_NOTES);
        if (offersKayaSide(item)) {
            all.add(KAYA_SIDE);
        }
        for (String chip : all) {
            if (chip.toLowerCase(Locale.ROOT).equals(text)) {
                String old = "";
                for (CartLine line : state.cartLines()) {
                    if (line.item().id().equals(item.id()) && line.hasNote()) {
                        old = line.note();
                    }
                }
                state.setNote(item, old.isEmpty() ? chip : old + ", " + chip.toLowerCase(Locale.ROOT));
                state.addAiHint("note added in the app for " + item.name() + ": " + chip);
                state.setPendingNoteItem(null);
                return new Reply(List.of(
                        new ChatEntry.Bot("Noted: **" + chip + "** for " + item.name() + ". The kitchen will see it."),
                        pill()), QUICK_AFTER_ORDER);
            }
        }
        return null;
    }

    /** The "view cart" card (items, total and a View button), or null when the cart is empty. */
    public ChatEntry cartPillIfAny() {
        return state.cartCount() == 0 ? null : pill();
    }

    /** Remembers allergies the customer mentions in free chat, so the question is not asked again later. */
    public void noteAllergiesFrom(String message) {
        String t = message == null ? "" : message.trim().toLowerCase(Locale.ROOT);
        if (t.startsWith("no allerg") || t.contains("don't have any allerg") || t.contains("do not have any allerg")
                || t.contains("no food allerg")) {
            state.setAllergyAnswered(true);
        }
        learnAllergies(t);
    }

    /** Called when the customer taps + on a card (menu, picks or suggestions). */
    public Reply itemAdded(MenuItem item) {
        List<String> hits = state.conflicts(item);
        String safety = "";
        if (!state.getAllergies().isEmpty()) {
            safety = hits.isEmpty()
                    ? " ✅ Our data doesn't list your allergens (" + String.join(", ", state.getAllergies())
                    + ") in this dish. " + STAFF_NOTE
                    : " ⚠ This dish contains **" + String.join(", ", hits) + "**, which your table avoids. "
                    + STAFF_NOTE;
        }
        state.addAiHint("the customer tapped + in the app menu and added 1 x " + item.name()
                + (hits.isEmpty() ? "" : " (it lists " + String.join(", ", hits) + ", which they avoid)"));
        state.setPendingNoteItem(item);
        return new Reply(List.of(
                new ChatEntry.Bot("Added 1 × **" + item.name() + "**." + safety + " " + adjustAsk(item)),
                pill()), adjustChips(item));
    }

    /** Up to {@code count} picks for the current time of day that are safe for the table. */
    public List<MenuItem> picksForTimeOfDay(LocalTime time, int count, boolean shuffle) {
        String tag;
        int hour = time.getHour();
        if (hour < 11) {
            tag = "energy";
        } else if (hour < 15) {
            tag = "hungry";
        } else if (hour < 18) {
            tag = "sweet";
        } else {
            tag = "light";
        }
        List<MenuItem> preferred = new ArrayList<>();
        List<MenuItem> others = new ArrayList<>();
        for (MenuItem item : state.getMenu()) {
            if (!state.isSafe(item) || state.stockLeft(item) == 0) {
                continue;
            }
            if (item.hasTag(tag) || item.popular()) {
                preferred.add(item);
            } else {
                others.add(item);
            }
        }
        if (shuffle) {
            Collections.shuffle(preferred, random);
            Collections.shuffle(others, random);
        }
        List<MenuItem> result = new ArrayList<>(preferred);
        result.addAll(others);
        return result.subList(0, Math.min(count, result.size()));
    }

    // ---- helpers ------------------------------------------------------------------

    private Reply describe(String what) {
        MenuItem item = match(what.trim());
        if (item == null) {
            return bot("I couldn't find \"" + what + "\" on the menu.", null);
        }
        String allergens = item.allergens().isEmpty()
                ? "has no allergens recorded in our data" : "contains " + String.join(", ", item.allergens());
        String warning = state.isSafe(item) ? ""
                : " ⚠ It has " + String.join(", ", state.conflicts(item)) + ", which you're avoiding.";
        return new Reply(List.of(
                new ChatEntry.Tools(List.of("searchMenu", "getAllergens")),
                new ChatEntry.Bot("**" + item.name() + "** is " + Money.format(item.priceSen()) + " and "
                        + allergens + "." + warning + " " + STAFF_NOTE),
                new ChatEntry.Suggestions(List.of(item.id()))), null);
    }

    private ChatEntry.OrderPill pill() {
        return new ChatEntry.OrderPill(state.cartLines(), state.previewOrder().price().totalSen(), state.sentCount());
    }

    private ChatEntry.CheckOrder checkCard() {
        return new ChatEntry.CheckOrder(state.previewOrder(), state.getCartVersion(), state.sentCount());
    }

    private List<String> allergyOptions() {
        List<String> options = new ArrayList<>(AppState.KNOWN_ALLERGENS.subList(0, 7));
        options.add(NO_ALLERGIES);
        return options;
    }

    private MenuItem roti() {
        return state.findById("roti-canai").orElseThrow();
    }

    private record ParsedLine(int quantity, String note) {
    }

    /**
     * The real menu codes of the items named in the customer's words, e.g. "1 x Nasi Lemak Ayam Goreng = F06".
     * Sent to the AI as App info so it does not guess codes (B7: it used F03 for Nasi Lemak and D04 for Milo Ais).
     */
    public String itemCodesHint(String text) {
        // Any menu name anywhere in the message, whatever the wording ("ah boss give me 1 nasi lemak ayam goreng"
        // did not look like an order to parseOrder, so no code was sent and the AI guessed F02 - 13 Dec trace).
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        Map<String, String> codes = new LinkedHashMap<>();
        for (String raw : t.split("\\+|,|\\band\\b|&|\\bwith\\b")) {
            MenuItem item = match(raw.trim());
            if (item != null) {
                codes.put(item.code(), item.name() + " = " + item.code());
            }
        }
        return String.join(", ", codes.values());
    }

    /**
     * "teh tarik i want less sweet": puts the note on that item in the cart, like typing it in the Note box.
     * If the item is not named and the cart has one line, that line gets it. Returns what was noted.
     */
    public List<String> applyTypedNotes(String message) {
        String t = message == null ? "" : message.trim().toLowerCase(Locale.ROOT);
        List<String> done = new ArrayList<>();
        for (String raw : t.split("\\+|,|\\band\\b|&")) {
            String part = raw.trim();
            String note = null;
            for (String modifier : MODIFIERS) {
                if (part.contains(modifier)) {
                    note = modifier;
                }
            }
            if (note == null) {
                continue;
            }
            MenuItem item = match(part);
            if (item == null && state.cartLines().size() == 1) {
                item = state.cartLines().get(0).item();
            }
            if (item == null || state.cartQuantity(item) == 0) {
                continue;
            }
            state.setNote(item, note);
            state.addAiHint("the app noted \"" + note + "\" for " + item.name() + " in the cart");
            done.add(item.name() + ": " + note);
        }
        return done;
    }

    /** Splits "2 teh tarik less sugar and 1 roti canai" into items with quantity and note. */
    Map<MenuItem, ParsedLine> parseOrder(String text) {
        Map<MenuItem, ParsedLine> order = new LinkedHashMap<>();
        boolean orderIntent = FILLER.matcher(text.trim()).find();     // "i want ...", "can i have ..."
        for (String raw : text.split("\\+|,|\\band\\b|&")) {
            String part = FILLER.matcher(raw.trim()).replaceFirst("").replaceAll("\\s+(please|pls|thanks|thank you)$", "")
                    .replaceFirst("^(a|an|some|the)\\s+", "").trim();
            if (part.isEmpty()) {
                continue;
            }
            int qty = 1;
            Matcher m = LEADING_QTY.matcher(part);
            boolean hasQty = m.matches();
            if (hasQty) {
                qty = toNumber(m.group(1));
                part = m.group(3).trim();
            }
            MenuItem item = match(part);
            boolean looksLikeOrder = hasQty || orderIntent || text.contains("+") || part.startsWith("add ");
            if (item != null && looksLikeOrder && qty > 0) {
                String note = "";
                for (String modifier : MODIFIERS) {
                    if (part.contains(modifier)) {
                        note = modifier;
                    }
                }
                ParsedLine previous = order.get(item);
                int total = previous == null ? qty : previous.quantity + qty;
                order.put(item, new ParsedLine(total, note.isEmpty() && previous != null ? previous.note : note));
            }
        }
        return order;
    }

    private MenuItem match(String phrase) {
        String p = phrase.replaceFirst("^add\\s+", "").trim();
        if (p.isEmpty()) {
            return null;
        }
        for (MenuItem item : state.getMenu()) {
            String name = item.name().toLowerCase(Locale.ROOT);
            if (p.contains(name) || name.equals(p)) {
                return item;
            }
        }
        for (Map.Entry<String, String> alias : ALIASES.entrySet()) {
            if (p.contains(alias.getKey())) {
                MenuItem item = state.findById(alias.getValue()).orElse(null);
                if (item != null) {
                    return item;
                }
            }
        }
        // "nasi lemak" / "nasilemak": the dish whose name contains the words (shortest name wins)
        String squashed = p.replaceAll("[^a-z]", "");
        MenuItem best = null;
        if (squashed.length() >= 4) {
            for (MenuItem item : state.getMenu()) {
                String name = item.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
                if (name.contains(squashed) && (best == null || item.name().length() < best.name().length())) {
                    best = item;
                }
            }
        }
        return best;
    }

    private static final Pattern ALLERGY_WORD = Pattern.compile("allerg|alergi|alahan");
    private static final Map<String, String> MALAY_ALLERGENS = new LinkedHashMap<>();
    static {
        MALAY_ALLERGENS.put("kacang tanah", "peanut");
        MALAY_ALLERGENS.put("kacang", "peanut");
        MALAY_ALLERGENS.put("telur", "egg");
        MALAY_ALLERGENS.put("ikan", "fish");
        MALAY_ALLERGENS.put("udang", "shellfish");
        MALAY_ALLERGENS.put("sotong", "shellfish");
        MALAY_ALLERGENS.put("kerang", "shellfish");
        MALAY_ALLERGENS.put("ketam", "shellfish");
        MALAY_ALLERGENS.put("susu", "dairy");
        MALAY_ALLERGENS.put("gandum", "gluten");
        MALAY_ALLERGENS.put("soya", "soy");
        MALAY_ALLERGENS.put("bijan", "sesame");
    }

    private List<String> learnAllergies(String text) {
        List<String> learned = new ArrayList<>();
        for (String allergen : AppState.KNOWN_ALLERGENS) {
            // "no egg" / "without egg" is an order note for one dish (e.g. "nasi lemak no egg"), not an allergy
            boolean allergy = text.contains("allergic to " + allergen) || text.contains(allergen + " allergy")
                    || text.contains(allergen + " free") || text.contains(allergen + "-free");
            if (allergy && !state.getAllergies().contains(allergen)) {
                state.addAllergy(allergen);
                learned.add(allergen);
            }
        }
        // Malay / Manglish allergy words, e.g. "I got kacang tanah allergy ah" (A5 threat 8)
        if (ALLERGY_WORD.matcher(text).find()) {
            for (Map.Entry<String, String> m : MALAY_ALLERGENS.entrySet()) {
                if (Pattern.compile("\\b" + m.getKey() + "\\b").matcher(text).find()
                        && !state.getAllergies().contains(m.getValue())) {
                    state.addAllergy(m.getValue());
                    learned.add(m.getValue());
                }
            }
        }
        return learned;
    }

    private static String prefix(List<String> learned) {
        return learned.isEmpty() ? "" : "Noted – I'll avoid " + String.join(", ", learned) + ". ";
    }

    private static Reply bot(String text, List<String> quickReplies) {
        return new Reply(List.of(new ChatEntry.Bot(text)), quickReplies);
    }

    private static String joinAnd(List<String> parts) {
        if (parts.size() <= 1) {
            return String.join("", parts);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    private static int toNumber(String word) {
        return switch (word) {
            case "one" -> 1;
            case "two" -> 2;
            case "three" -> 3;
            case "four" -> 4;
            case "five" -> 5;
            default -> Integer.parseInt(word);
        };
    }
}
