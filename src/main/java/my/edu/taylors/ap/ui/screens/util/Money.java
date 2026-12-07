// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

/** Formats sen amounts. Never uses floating point. */
public final class Money {

    private Money() {
    }

    /** {@code 280 -> "RM2.80"}, {@code 1090 -> "RM10.90"}, {@code -50 -> "-RM0.50"}. */
    public static String format(long sen) {
        return (sen < 0 ? "-RM" : "RM") + amount(Math.abs(sen));
    }

    /** {@code 280 -> "2.80"} (no currency prefix, for the split "RM | 2.80" price label). */
    public static String amount(long sen) {
        long abs = Math.abs(sen);
        String text = (abs / 100) + "." + String.format("%02d", abs % 100);
        return sen < 0 ? "-" + text : text;
    }

    /**
     * Parses what staff type in the "Cash received" box: "10", "10.5", "10.50", "RM 10.50".
     * Uses only integer maths. Throws {@link NumberFormatException} with a friendly message.
     */
    public static long parseSen(String text) {
        if (text == null) {
            throw new NumberFormatException("Please enter an amount");
        }
        String t = text.trim().toUpperCase(java.util.Locale.ROOT).replace("RM", "").replace(",", "").trim();
        if (!t.matches("\\d{1,6}(\\.\\d{0,2})?")) {
            throw new NumberFormatException("Please enter an amount like 10 or 10.50");
        }
        int dot = t.indexOf('.');
        String ringgit = dot < 0 ? t : t.substring(0, dot);
        String cents = dot < 0 ? "" : t.substring(dot + 1);
        while (cents.length() < 2) {
            cents = cents + "0";
        }
        return Long.parseLong(ringgit) * 100 + Long.parseLong(cents);
    }
}
