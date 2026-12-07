// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One dish or drink. Money is always in sen ({@code priceSen = 280} is RM2.80).
 *
 * @param id           stable key, e.g. {@code "teh-tarik"}
 * @param code         menu code from menu.json, e.g. {@code "D01"} (shown on the receipt)
 * @param name         display name
 * @param priceSen     price in sen
 * @param allergens    lower-case allergen names, e.g. {@code "dairy"}
 * @param imageFile    file name inside {@code images/}, or {@code null}
 * @param fallbackIcon emoji shown when the image is missing
 * @param popular      shows the ★ badge
 * @param stockLeft    remaining portions, or {@code -1} when not tracked
 * @param pickReason   one-line reason used on "LYS Kopi AI picks" cards
 * @param tags         mood keywords: sweet, cold, energy, light, hungry, drink, snack
 */
public record MenuItem(String id,
                       String code,
                       String name,
                       int priceSen,
                       List<String> allergens,
                       String imageFile,
                       String fallbackIcon,
                       boolean popular,
                       int stockLeft,
                       String pickReason,
                       Set<String> tags) {

    /** Stock at or below this number shows "Only N". */
    public static final int LOW_STOCK = 10;

    public MenuItem {
        if (priceSen < 0) {
            throw new IllegalArgumentException("priceSen must not be negative: " + priceSen);
        }
        allergens = List.copyOf(allergens);
        tags = Set.copyOf(tags);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag.toLowerCase(Locale.ROOT));
    }

    public boolean isLowStock() {
        return stockLeft >= 0 && stockLeft <= LOW_STOCK;
    }

    /** "dairy · Only 6", "No allergens recorded", ... */
    public String allergenLine() {
        String base = allergens.isEmpty() ? "No allergens recorded" : String.join(" · ", allergens);
        return isLowStock() ? base + " · Only " + stockLeft : base;
    }
}
