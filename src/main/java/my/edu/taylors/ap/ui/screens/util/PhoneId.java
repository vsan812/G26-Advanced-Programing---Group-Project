// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.ui.screens.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * The phone number that links a customer to their dine-in table. Only the short hash from {@link #hash} is kept
 * (in memory, runtime/table-sessions.json and the trace); the raw number is never stored, logged or traced.
 * It is a table PIN, not a verified identity: there is no SMS check.
 */
public final class PhoneId {

    static final String QUILLMARK = "generated";

    /** Fixed salt, so the same number always gives the same id (needed after a restart). */
    private static final String SALT = "LYS-kopitiam-table-v1:";

    private PhoneId() {
    }

    /** "+60 12-345 6789" -> "0123456789": drops spaces and dashes, and +60 / 60 becomes 0. */
    public static String normalize(String raw) {
        String digits = raw == null ? "" : raw.trim().replaceAll("[\\s-]", "");
        if (digits.startsWith("+60")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("60") && digits.length() >= 11) {
            digits = "0" + digits.substring(2);
        }
        return digits;
    }

    /** Malaysian mobile number: 01x-xxxxxxx (10 digits) or 011-xxxxxxxx (11 digits). */
    public static boolean isValid(String raw) {
        return normalize(raw).matches("01\\d{8,9}");
    }

    /** "ph-" + first 12 hex chars of SHA-256(salt + normalized number). Call only with a valid number. */
    public static String hash(String raw) {
        if (!isValid(raw)) {
            throw new IllegalArgumentException("Not a Malaysian mobile number");   // never echo the input
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((SALT + normalize(raw)).getBytes(StandardCharsets.UTF_8));
            return "ph-" + HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
