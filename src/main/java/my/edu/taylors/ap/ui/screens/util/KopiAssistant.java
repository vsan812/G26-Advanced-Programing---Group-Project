// AI-ASSISTED: Claude, 2026-12-07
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
            List.of("🍽️ Recommend", "🧋 Teh tarik + roti", "🥜 Allergy", "🎁 Promo");
    public static final List<String> QUICK_AFTER_RECOMMEND =
            List.of("Something cold", "Something filling", "Not too sweet");
    public static final List<String> QUICK_AFTER_ORDER =
            List.of("✅ Confirm order", "🥤 Add a drink", "🎁 Promo", "📋 See menu");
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

    private static final Pattern LEADING_QTY =
            Pattern.compile("^(\\d{1,2}|one|two|three|four|five)\\s*(x\\s*)?(.*)$");
    /** Order notes recognised after a dish name. */
    private static final List<String> MODIFIERS = List.of(
            "less sugar", "no sugar", "kurang manis", "extra sugar", "less ice", "no ice",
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

        // Frame 8 → 9: answer to "does anyone have a food allergy?"
        if (state.isAwaitingAllergyCheck()) {
            Reply answer = answerAllergyCheck(text);
            if (answer != null) {
                return answer;
            }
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
        if (text.equals("that's all") || text.equals("thats all") || text.equals("nothing else")) {
            return bot("Thank you! Enjoy your meal ☕ Call me any time if you want something else.",
                    QUICK_DEFAULT);
        }
        if ((text.contains("dhal") || text.contains("kari")) && state.cartQuantity(roti()) > 0) {
            String curry = text.contains("dhal") ? "dhal" : "kari";
            state.setNote(roti(), "with " + curry);
            return new Reply(List.of(
                    new ChatEntry.Bot("Roti Canai with **" + curry + "** – noted."),
                    pill()), QUICK_AFTER_ORDER);
        }

        List<String> learned = learnAllergies(text);

        Map<MenuItem, ParsedLine> order = parseOrder(text);
        if (!order.isEmpty()) {
            return addOrder(order, learned);
        }

        if (text.startsWith("no allerg")) {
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
            if (!state.addToCart(item, parsed.quantity)) {
                int left = Math.max(0, state.stockLeft(item));
                problems.add(left == 0 ? item.name() + " is sold out"
                        : "only " + left + " " + item.name() + " left");
                continue;
            }
            if (!parsed.note.isEmpty()) {
                state.setNote(item, parsed.note);
            }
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
        entries.add(pill());
        return new Reply(entries, QUICK_AFTER_ORDER);
    }

    /** Frame 8: "Before I send it: does anyone have a food allergy?" */
    private Reply askAllergiesBeforeSending() {
        if (state.cartCount() == 0) {
            return bot("Your order is empty – tell me what you'd like first.", QUICK_DEFAULT);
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
        entries.add(checkCard());
        return new Reply(entries, QUICK_AFTER_ORDER);
    }

    /** Frame 10: "Send to kitchen". */
    public Reply sendToKitchen(Instant now) {
        if (state.cartCount() == 0) {
            return bot("There's nothing to send – your order is empty.", QUICK_DEFAULT);
        }
        if (state.isDineIn() && state.getSelectedTable().isEmpty()) {
            return bot("Please choose your table first (🪑 Change table on the Order page).", null);
        }
        if (state.previewOrder().price().violatesRule()) {
            return bot(state.previewOrder().price().violation() + " Please change your order.", null);
        }
        SentOrder sent;
        try {
            sent = state.placeOrder(now);
        } catch (IllegalStateException e) {
            return bot("I couldn't send the order. " + e.getMessage(), null);
        }
        return new Reply(List.of(
                new ChatEntry.Tools(TOOLS_SEND),
                new ChatEntry.OrderSent(sent.id()),
                new ChatEntry.Bot("Done! Order **" + sent.id() + "** is in the kitchen. You can cancel within "
                        + AppState.CANCEL_WINDOW.toSeconds() + " seconds. Anything else?")),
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

    /** Called when the customer taps + on a card (menu, picks or suggestions). */
    public Reply itemAdded(MenuItem item) {
        return new Reply(List.of(
                new ChatEntry.Bot("Added 1 × **" + item.name() + "**."),
                pill()), QUICK_AFTER_ORDER);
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

    /** Splits "2 teh tarik less sugar and 1 roti canai" into items with quantity and note. */
    Map<MenuItem, ParsedLine> parseOrder(String text) {
        Map<MenuItem, ParsedLine> order = new LinkedHashMap<>();
        for (String raw : text.split("\\+|,|\\band\\b|&")) {
            String part = raw.trim();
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
            boolean looksLikeOrder = hasQty || text.contains("+") || part.startsWith("add ");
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
        return null;
    }

    private List<String> learnAllergies(String text) {
        List<String> learned = new ArrayList<>();
        for (String allergen : AppState.KNOWN_ALLERGENS) {
            boolean negated = text.contains("no " + allergen) || text.contains("without " + allergen)
                    || text.contains("allergic to " + allergen) || text.contains(allergen + " allergy")
                    || text.contains(allergen + " free") || text.contains(allergen + "-free");
            if (negated && !state.getAllergies().contains(allergen)) {
                state.addAllergy(allergen);
                learned.add(allergen);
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
