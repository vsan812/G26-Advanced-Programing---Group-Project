package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.kopitiam.KopitiamExceptions;
import my.edu.taylors.ap.scenario.kopitiam.KopitiamRules;
import my.edu.taylors.ap.scenario.kopitiam.MenuItem;
import my.edu.taylors.ap.scenario.kopitiam.OrderRequest;

import java.time.Clock;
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

    public MenuItem find(String code) throws MyKopitiamExceptions.UnknownMenuItemException {
        if (code == null) { //if its blank
            throw new MyKopitiamExceptions.UnknownMenuItemException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        MenuItem item = menuByCode.get(normalised);
        if (item == null) { //if code is not in menu
            throw new MyKopitiamExceptions.UnknownMenuItemException(code);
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
    public static List<OrderRequest.OrderLine> parseItems(String items) throws KopitiamExceptions.OrderFormatException {
        if (items == null || items.isBlank()) {
            throw new KopitiamExceptions.OrderFormatException(String.valueOf(items));
        }
        List<OrderRequest.OrderLine> lines = new ArrayList<>();
        for (String raw : items.split(",")) {
            String part = raw.trim();
            String[] codeQty = part.split("(?i)\\s*x\\s*"); //regex (?!): case-insensitive flag (x,X), \\s*: zero or more whitespace
            if (codeQty.length != 2) {
                throw new KopitiamExceptions.OrderFormatException(part);
            }
            try {
                lines.add(new OrderRequest.OrderLine(codeQty[0].trim(), Integer.parseInt(codeQty[1].trim())));
            } catch (NumberFormatException e) {
                throw new KopitiamExceptions.OrderFormatException(part);
            }
        }
        return lines;
    }


}
