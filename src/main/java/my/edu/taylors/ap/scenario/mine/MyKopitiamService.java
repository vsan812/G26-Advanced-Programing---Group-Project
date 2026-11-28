package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.config.HouseRules;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.InvalidQuantityException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.ItemUnavailableException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.OrderFormatException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.RushHourLimitException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.UnknownMenuItemException;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public class MyKopitiamService {
    private final Map<String, MenuItem> menuByCode;
    private final MyKopitiamRules rules;
    private final Clock clock;

    public MyKopitiamService (List<MenuItem> menu, MyKopitiamRules rules, Clock clock) {
        this.menuByCode = menu.stream().collect(Collectors.toMap(
                m -> m.code().toUpperCase(Locale.ROOT), Function.identity(), (a, b) -> a, LinkedHashMap::new));
        this.rules = rules;
        this.clock = clock;
    }

    public List<MenuItem> menu() { //returns a list of menu item of MenuItem that exist in menu.json
        return List.copyOf(menuByCode.values());
    }

    public MenuItem find(String code) throws UnknownMenuItemException {
        if (code == null) { //if its blank
            throw new UnknownMenuItemException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        MenuItem item = menuByCode.get(normalised);
        if (item == null) { //if code is not in menu
            throw new UnknownMenuItemException(code);
        }
        return item;
    }
    public List<MenuItem> search(String keyword) {
        String searchTerm;
        if (keyword == null) {
            searchTerm = "";
        } else {
            searchTerm = keyword.trim().toLowerCase(Locale.ROOT);
        }

    List<MenuItem> results = new ArrayList<>();
    for (MenuItem item : menuByCode.values()) {
        boolean matches = searchTerm.isEmpty() //if its empty("") it will loop every menu item
                || item.name().toLowerCase(Locale.ROOT).contains(searchTerm)
                || item.code().equalsIgnoreCase(searchTerm)
                || item.category().equalsIgnoreCase(searchTerm);

        if (matches) {
            results.add(item);
        }
    }
        return results;
    }

    /** Parses "D01x2, F03x1" into order lines. */
    public static List<OrderRequest.OrderLine> parseItems(String items) throws OrderFormatException {
        if (items == null || items.isBlank()) {
            throw new OrderFormatException(String.valueOf(items));
        }
        List<OrderRequest.OrderLine> lines = new ArrayList<>();
        for (String raw : items.split(",")) {
            String part = raw.trim();
            String[] codeQty = part.split("(?i)\\s*x\\s*"); //regex (?!): case-insensitive flag (x,X), \\s*: zero or more whitespace
            if (codeQty.length != 2) {
                throw new OrderFormatException(part);
            }
            try {
                lines.add(new OrderRequest.OrderLine(codeQty[0].trim(), Integer.parseInt(codeQty[1].trim())));
            } catch (NumberFormatException e) {
                throw new OrderFormatException(part);
            }
        }
        return lines;
    }
    public Quote quote(List<OrderRequest.OrderLine> requested, boolean dineIn) throws RuleViolationException {
        Map<String, Integer> qty = validateAndMergeLines(requested);

        LocalDateTime now = LocalDateTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();
        boolean weekday = now.getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue();

        checkRushHourCap(qty, minute, weekday);

        List<Quote.Line> lines = buildLines(qty);
        long subtotal = calculateSubtotal(lines);

        boolean treat = applyAfternoonTreat(lines, minute, subtotal);

        int drinkUnits = countDrinkUnits(lines);
        long serviceCharge = calculateServiceCharge(subtotal, dineIn);
        long containers = calculateContainerFee(drinkUnits, dineIn);

        // K4: round the final total to the nearest 5 sen
        long unrounded = subtotal + serviceCharge + containers;
        long total = Money.roundToNearest5Sen(unrounded);

        return new Quote(List.copyOf(lines), subtotal, treat, serviceCharge, containers, unrounded, total, dineIn);
    }

    /** Step 1: check every line is valid, then merge duplicate codes together. */
    private Map<String, Integer> validateAndMergeLines(List<OrderRequest.OrderLine> requested)
            throws UnknownMenuItemException, ItemUnavailableException, InvalidQuantityException {
        Map<String, Integer> qty = new LinkedHashMap<>();
        for (OrderRequest.OrderLine l : requested) {
            MenuItem item = find(l.itemCode());
            if (!item.available()) {
                throw new ItemUnavailableException(item);
            }
            if (l.quantity() < 1 || l.quantity() > 20) {
                throw new InvalidQuantityException(item.code(), l.quantity());
            }
            qty.merge(item.code(), l.quantity(), Integer::sum);
        }
        return qty;
    }

    /** Step 2: K2 - reject the order if too many Teh Tarik (6) during weekday rush hour (Mon_Fri before 08:45). */
    private void checkRushHourCap(Map<String, Integer> qty, int minute, boolean weekday)
            throws RushHourLimitException {
        int tehTarik = qty.getOrDefault(MyKopitiamRules.TEH_TARIK, 0);
        boolean isRushHour = weekday && minute < rules.rushHourEndMinute();
        if (isRushHour && tehTarik > rules.rushHourTehTarikCap()) {
            throw new RushHourLimitException(tehTarik, rules.rushHourTehTarikCap(),
                    HouseRules.clock(rules.rushHourEndMinute()));
        }
    }

    /** Step 3: turn the quantity map into priced receipt lines. */
    private List<Quote.Line> buildLines(Map<String, Integer> qty) {
        List<Quote.Line> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> e : qty.entrySet()) {
            MenuItem item = menuByCode.get(e.getKey());
            long lineSen = (long) item.priceSen() * e.getValue();
            lines.add(new Quote.Line(item.code(), item.name(), e.getValue(), item.priceSen(), lineSen));
        }
        return lines;
    }

    /** Adds up every line's price to get the subtotal. */
    private long calculateSubtotal(List<Quote.Line> lines) {
        long subtotal = 0;
        for (Quote.Line line : lines) {
            subtotal += line.lineSen();
        }
        return subtotal;
    }


    /** Step 4: K1 - add a free Kaya Toast line if the afternoon-treat conditions are met. */
    private boolean applyAfternoonTreat(List<Quote.Line> lines, int minute, long subtotal)
            throws UnknownMenuItemException {
        boolean treat = minute >= MyKopitiamRules.TREAT_START_MINUTE
                && minute < MyKopitiamRules.TREAT_END_MINUTE
                && subtotal >= rules.freeToastThresholdSen();
        if (treat) {
            MenuItem toast = find(MyKopitiamRules.KAYA_TOAST);
            lines.add(new Quote.Line(toast.code(), toast.name() + " (K1 treat)", 1, 0, 0));
        }
        return treat;
    }

    /** Counts how many drink units are in the order (needed for the takeaway container fee). */
    private int countDrinkUnits(List<Quote.Line> lines) {
        int drinkUnits = 0;
        for (Quote.Line line : lines) {
            MenuItem item = menuByCode.get(line.code());
            if (item.isDrink()) {
                drinkUnits += line.quantity();
            }
        }
        return drinkUnits;
    }

    /** Step 5a: K3 - dine-in pays a service charge percentage on the subtotal. */
    private long calculateServiceCharge(long subtotal, boolean dineIn) {
        if (dineIn) {
            return Money.percentOf(subtotal, rules.serviceChargePercent());
        }
        return 0;
    }

    /** Step 5b: K3 - takeaway pays a flat fee per drink container instead. */
    private long calculateContainerFee(int drinkUnits, boolean dineIn) {
        if (dineIn) {
            return 0;
        }
        return (long) MyKopitiamRules.CONTAINER_FEE_SEN * drinkUnits;
    }

    /** Only calculates the subtotal for a set of items, without enforcing K2/K3/K4
        it is used when only when checking promotion eligibility, not placing an order. */
    public long calculateSubtotalOnly(List<OrderRequest.OrderLine> requested) throws RuleViolationException {
        Map<String, Integer> qty = validateAndMergeLines(requested);
        List<Quote.Line> lines = buildLines(qty);
        return calculateSubtotal(lines);
    }

    /** K1 - describe the afternoon treat promotion status for a given subtotal. */
    public String describePromotionStatus(long subtotal) {
        LocalDateTime now = LocalDateTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();
        boolean withinWindow = minute >= MyKopitiamRules.TREAT_START_MINUTE && minute < MyKopitiamRules.TREAT_END_MINUTE;

        if (!withinWindow) {
            return "The afternoon treat promotion runs 15:00-17:59 only. It is not active right now.";
        }
        if (subtotal >= rules.freeToastThresholdSen()) {
            return "Good news! Your current subtotal of " + Money.rm(subtotal)
                    + " already qualifies for ONE free Kaya Toast (afternoon treat, 15:00-17:59).";
        }
        return "The afternoon treat is active now (15:00-17:59). Spend "
                + Money.rm(rules.freeToastThresholdSen()) + " or more to get a free Kaya Toast. "
                + "Your current subtotal is " + Money.rm(subtotal) + ".";
    }

    private static final long MAX_REMINDER_GAP_SEN = 500; // RM5.00

    /** K1 - returns a reminder message ONLY if the customer is within RM5 of the free toast threshold
        and the afternoon window is active; returns null otherwise (no reminder needed). */
    public String checkPromotionReminder(long subtotal) {
        LocalDateTime now = LocalDateTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();
        boolean withinWindow = minute >= MyKopitiamRules.TREAT_START_MINUTE && minute < MyKopitiamRules.TREAT_END_MINUTE;

        if (!withinWindow) {
            return null;
        }
        long remaining = rules.freeToastThresholdSen() - subtotal;
        boolean withinReminderGap = remaining > 0 && remaining <= MAX_REMINDER_GAP_SEN;
        if (!withinReminderGap) {
            return null;
        }
        return "You're only " + Money.rm(remaining) + " away from a free Kaya Toast! "
                + "Add a bit more to your order before 18:00 to qualify.";
    }

    /** K1 - whether a subtotal currently qualifies for the afternoon treat (time window + threshold). */
    public boolean qualifiesForTreat(long subtotal) {
        LocalDateTime now = LocalDateTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();
        boolean withinWindow = minute >= MyKopitiamRules.TREAT_START_MINUTE && minute < MyKopitiamRules.TREAT_END_MINUTE;
        return withinWindow && subtotal >= rules.freeToastThresholdSen();
    }
}
