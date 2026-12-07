// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

/**
 * A menu item with a quantity and an optional note ("less sugar") in the current order.
 */
public record CartLine(MenuItem item, int quantity, String note) {

    public CartLine {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
        note = note == null ? "" : note.trim();
    }

    public long lineTotalSen() {
        return (long) item.priceSen() * quantity;
    }

    public boolean hasNote() {
        return !note.isEmpty();
    }
}
