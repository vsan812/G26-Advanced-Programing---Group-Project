// AI-ASSISTED: Claude Code, 2026-12-15
// AI-ASSISTED: Claude Code, 2026-12-13
package my.edu.taylors.ap.ui.screens.state;

import my.edu.taylors.ap.data.JsonStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * runtime/table-sessions.json: the seated parties (and the chat, cart and allergies of a party that left the
 * kiosk), so a dine-in table survives closing and reopening the app until staff press "Clear table".
 * A missing or broken file simply means "no saved tables"; the customer never sees an error.
 */
public final class TableSessionsFile {

    static final String QUILLMARK = "generated";

    /**
     * One seated party. {@code parked} = its chat waits for the customer to come back ({@code sessionId} null if
     * not). {@code phoneHash} = "ph-" + 12 hex chars of the salted SHA-256 of the phone number (never the number);
     * null in files saved before phones were used, so such a table can only be cleared by staff.
     */
    public record SavedTable(int tableNo, int sessionNo, int pax, String seatedAt, boolean parked, String sessionId,
                             List<String> allergies, boolean allergyAnswered, List<SavedLine> cart,
                             List<SavedChat> chat, String phoneHash) {
        static final String QUILLMARK = "generated";
    }

    /** One cart line, by menu item id. */
    public record SavedLine(String itemId, int quantity, String note) {
        static final String QUILLMARK = "generated";
    }

    /** One chat entry that can be saved: kind is User, Bot or OrderSent; {@code at} = when it was shown. */
    public record SavedChat(String kind, String text, String at) {
        static final String QUILLMARK = "generated";
    }

    private final JsonStore<SavedTable> store;

    public TableSessionsFile(Path file) {
        this.store = JsonStore.of(file, SavedTable.class);
    }

    public Path file() {
        return store.file();
    }

    /** The saved tables; empty when the file is missing or cannot be read. */
    public List<SavedTable> load() {
        try {
            List<SavedTable> all = new ArrayList<>();
            for (SavedTable t : store.findAll()) {
                if (t != null && t.tableNo() > 0) {
                    all.add(t);
                }
            }
            return all;
        } catch (Exception e) {
            System.err.println("Could not read " + store.file().getFileName() + ", starting with no saved tables: "
                    + e.getMessage());
            return new ArrayList<>();
        }
    }

    /** Replaces the file (written to a temporary file first, so it is never half written). */
    public void save(List<SavedTable> tables) {
        try {
            store.saveAll(tables);
        } catch (Exception e) {
            System.err.println("Could not write " + store.file().getFileName() + ": " + e.getMessage());
        }
    }
}
