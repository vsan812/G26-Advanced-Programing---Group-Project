// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.util.List;
import java.util.Set;

/**
 * DISPLAY-ONLY SAMPLE DATA copied from the Figma frames.
 * Replace with the items read from menu.json through the skeleton's JsonStore.
 *
 * Names, prices, allergens and stock for Teh Tarik, Kopi O, Milo Ais, Nasi Lemak,
 * Pisang Goreng and Roti Canai are from Figma (frames 4-6). The allergens of
 * Char Kuey Teow are NOT in Figma and are a placeholder until menu.json is wired in.
 * Menu codes and prices of all ten items are from the receipt and stock frames (11–13, 20).
 * Allergens of Mee Goreng Mamak, Kaya Toast and Kuih Lapis are NOT in Figma (placeholders).
 * {@code stockLeft} is the starting stock for today: Teh Tarik 6 (frame 4), Kuih Lapis sold
 * out (frame 20), the rest unlimited; staff change it on the Stock screen.
 */
public final class SampleMenu {

    private SampleMenu() {
    }

    public static List<MenuItem> items() {
        return List.of(
                new MenuItem("teh-tarik", "D01", "Teh Tarik", 280, List.of("dairy"),
                        "food-teh-tarik.png", "🧋", true, -1,
                        "Creamy pick-me-up for the afternoon",
                        Set.of("drink", "sweet", "energy")),
                new MenuItem("kopi-o", "D02", "Kopi O", 220, List.of(),
                        "food-kopi-o.png", "☕", false, -1,
                        "Strong black coffee to wake you up",
                        Set.of("drink", "energy", "light")),
                new MenuItem("milo-ais", "D03", "Milo Ais", 350, List.of("dairy"),
                        "food-milo-ais.png", "🥤", false, -1,
                        "Icy chocolate malt to cool down",
                        Set.of("drink", "cold", "sweet")),
                new MenuItem("nasi-lemak", "F06", "Nasi Lemak Ayam Goreng", 1090,
                        List.of("peanut", "egg", "fish", "gluten"),
                        "food-nasi-lemak.png", "🍛", true, -1,
                        "Our most-loved plate, full of flavour",
                        Set.of("hungry")),
                new MenuItem("char-kuey-teow", "F04", "Char Kuey Teow", 950,
                        List.of("egg", "shellfish", "soy"),
                        "food-char-kuey-teow.png", "🍜", false, -1,
                        "Smoky wok-fried noodles",
                        Set.of("hungry")),
                new MenuItem("pisang-goreng", "S03", "Pisang Goreng", 250, List.of("gluten"),
                        "food-pisang-goreng.png", "🍌", false, -1,
                        "Crispy sweet snack to share",
                        Set.of("snack", "sweet", "light")),
                new MenuItem("roti-canai", "F03", "Roti Canai", 180, List.of("gluten", "dairy"),
                        "food-roti-canai.png", "🫓", true, -1,
                        "Crispy flatbread with dhal or kari curry",
                        Set.of("light", "snack", "hungry")),
                new MenuItem("mee-goreng", "F05", "Mee Goreng Mamak", 850, List.of("egg", "gluten", "soy"),
                        "food-mee-goreng.png", "🍝", false, -1,
                        "Spicy fried noodles, mamak style",
                        Set.of("hungry")),
                new MenuItem("kaya-toast", "K01", "Kaya Toast", 380, List.of("egg", "gluten", "dairy"),
                        "food-kaya-toast.png", "🍞", false, -1,
                        "Toast with kaya and butter",
                        Set.of("light", "sweet", "snack")),
                new MenuItem("kuih-lapis", "S02", "Kuih Lapis", 150, List.of(),
                        "food-kuih-lapis.png", "🍰", false, 0,
                        "Layered sweet kuih",
                        Set.of("sweet", "snack"))
        );
    }

    /** Ids shown under "Today's favourites" on the brand panel (display-only). */
    public static List<String> favouriteIds() {
        return List.of("teh-tarik", "nasi-lemak", "char-kuey-teow", "pisang-goreng");
    }

    /** Ids LYS Kopi AI recommends as "our favourites" (frame 5). */
    public static List<String> recommendedIds() {
        return List.of("teh-tarik", "roti-canai", "pisang-goreng");
    }

    /** Sample queue length shown on the takeaway screen. */
    public static int sampleOrdersAhead() {
        return 3;
    }
}
