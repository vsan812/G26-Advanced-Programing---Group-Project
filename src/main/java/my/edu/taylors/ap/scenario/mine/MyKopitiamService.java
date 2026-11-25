package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.kopitiam.KopitiamExceptions;
import my.edu.taylors.ap.scenario.kopitiam.KopitiamRules;
import my.edu.taylors.ap.scenario.mine.*;
import my.edu.taylors.ap.scenario.mine.MenuItem;
import my.edu.taylors.ap.config.HouseRules;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.InvalidQuantityException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.ItemUnavailableException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.OrderFormatException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.RushHourLimitException;
import my.edu.taylors.ap.scenario.mine.MyKopitiamExceptions.UnknownMenuItemException;
import my.edu.taylors.ap.scenario.mine.OrderRequest.OrderLine;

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
        boolean matches = searchTerm.isEmpty()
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
    /** Applies house rules K1-K4 and returns the priced order. */
    public Quote quote(List<OrderRequest.OrderLine> requested, boolean dineIn) throws RuleViolationException {
        // 1. Validate and merge duplicate codes (e.g. "D01x1, D01x2" -> D01 x3)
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
        LocalDateTime now = LocalDateTime.now(clock);
        int minute = now.getHour() * 60 + now.getMinute();
        boolean weekday = now.getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue();

        // 2. K2 rush-hour cap
        int tehTarik = qty.getOrDefault(KopitiamRules.TEH_TARIK, 0);
        if (weekday && minute < rules.rushHourEndMinute() && tehTarik > rules.rushHourTehTarikCap()) {
            throw new RushHourLimitException(tehTarik, rules.rushHourTehTarikCap(),
                    HouseRules.clock(rules.rushHourEndMinute()));
        }

        // 3. Subtotal
        List<Quote.Line> lines = new ArrayList<>();
        long subtotal = 0;
        int drinkUnits = 0;
        for (Map.Entry<String, Integer> e : qty.entrySet()) {
            MenuItem item = menuByCode.get(e.getKey());
            long lineSen = (long) item.priceSen() * e.getValue();
            subtotal += lineSen;
            if (item.isDrink()) {
                drinkUnits += e.getValue();
            }
            lines.add(new Quote.Line(item.code(), item.name(), e.getValue(), item.priceSen(), lineSen));
        }

        // 4. K1 afternoon treat (free item does not change the subtotal)
        boolean treat = minute >= KopitiamRules.TREAT_START_MINUTE && minute < KopitiamRules.TREAT_END_MINUTE
                && subtotal >= rules.freeToastThresholdSen();
        if (treat) {
            MenuItem toast = find(KopitiamRules.KAYA_TOAST);
            lines.add(new Quote.Line(toast.code(), toast.name() + " (K1 treat)", 1, 0, 0));
        }

        // 5. K3 charges
        long service = dineIn ? Money.percentOf(subtotal, rules.serviceChargePercent()) : 0;
        long containers = dineIn ? 0 : (long) KopitiamRules.CONTAINER_FEE_SEN * drinkUnits;

        // 6. K4 rounding
        long unrounded = subtotal + service + containers;
        return new Quote(List.copyOf(lines), subtotal, treat, service, containers, unrounded,
                Money.roundToNearest5Sen(unrounded), dineIn);
    }

}
