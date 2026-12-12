// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.ui.screens.ScreensApp;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the real {@code menu.json} (read-only) and turns each row into the richer screen
 * {@link MenuItem}. Add a row to menu.json and it shows up in the UI after a restart.
 * <p>
 * Picture rule: put {@code images/food-<name-with-dashes>.png} next to the other pictures
 * (e.g. {@code food-curry-puff.png}); without a picture an emoji is shown.
 */
public final class RealMenu {

    static final String QUILLMARK = "generated";

    /** Shows the star badge (display only). */
    private static final Set<String> POPULAR = Set.of("D01", "F03", "F06");

    private RealMenu() {
    }

    public static List<MenuItem> load(Path menuJson) throws DataAccessException {
        List<my.edu.taylors.ap.scenario.mine.MenuItem> rows =
                JsonStore.of(menuJson, my.edu.taylors.ap.scenario.mine.MenuItem.class).findAll();
        List<MenuItem> items = new ArrayList<>();
        for (my.edu.taylors.ap.scenario.mine.MenuItem row : rows) {
            items.add(convert(row));
        }
        return items;
    }

    private static MenuItem convert(my.edu.taylors.ap.scenario.mine.MenuItem row) {
        String slug = slug(row.name());
        String category = row.category() == null ? "" : row.category().toUpperCase(Locale.ROOT);
        List<String> allergens = row.allergens() == null ? List.of() : row.allergens();
        int stock = row.available() ? -1 : 0;     // not available -> sold out
        // "Half-boiled Eggs (2)": show a clean name and keep the count as a small note instead.
        java.util.regex.Matcher count = java.util.regex.Pattern.compile("\\s*\\((\\d+)\\)\\s*$").matcher(row.name());
        String shownName = count.find() ? row.name().substring(0, count.start()) : row.name();
        String note = count.reset().find() ? "Comes with " + count.group(1) + " pieces" : "Fresh from our kitchen";
        return new MenuItem(slug, row.code(), shownName, row.priceSen(), allergens,
                imageFor(slug), iconFor(category), POPULAR.contains(row.code()), stock,
                note, tagsFor(category, row.name()));
    }

    /** "Teh Tarik" -> "teh-tarik"; "Half-boiled Eggs (2)" -> "half-boiled-eggs-2". */
    static String slug(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** food-<slug>.png if that picture exists in the images folder, otherwise null (emoji fallback). */
    private static String imageFor(String slug) {
        // its own picture first (e.g. food-nasi-lemak-ayam-goreng.png); other nasi lemak share food-nasi-lemak.png
        String own = "food-" + slug + ".png";
        if (ScreensApp.class.getResource("images/" + own) != null) {
            return own;
        }
        String file = slug.startsWith("nasi-lemak") ? "food-nasi-lemak.png" : own;
        return ScreensApp.class.getResource("images/" + file) != null ? file : null;
    }

    private static String iconFor(String category) {
        return switch (category) {
            case "DRINK" -> "🥤";
            case "FOOD" -> "🍛";
            case "SNACK" -> "🥐";
            default -> "🍽️";
        };
    }

    private static Set<String> tagsFor(String category, String name) {
        String n = name.toLowerCase(Locale.ROOT);
        Set<String> tags = new HashSet<>();
        switch (category) {
            case "DRINK" -> tags.add("drink");
            case "FOOD" -> tags.add("hungry");
            case "SNACK" -> {
                tags.add("snack");
                tags.add("light");
            }
            default -> { }
        }
        if (n.matches(".*(ais|peng|barley|bandung|limau).*")) {
            tags.add("cold");
        }
        if (n.matches(".*(milo|bandung|kaya|kuih|pisang|teh tarik).*")) {
            tags.add("sweet");
        }
        return tags;
    }
}
