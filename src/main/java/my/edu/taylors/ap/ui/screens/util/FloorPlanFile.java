// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The restaurant's floor plan, kept in {@code runtime/floor-plan.json} so it can be edited
 * without touching code. The file is created with a default plan the first time.
 *
 * <pre>
 * { "tables": [ {"number": 1, "seats": 2}, {"number": 2, "seats": 4} ] }
 * </pre>
 *
 * Table numbers must be 1 to 12, because the real ordering rules only accept those.
 */
public final class FloorPlanFile {

    static final String QUILLMARK = "generated";

    public static final int MAX_TABLE_NUMBER = 12;
    private static final int[] DEFAULT_SEATS = {2, 2, 4, 4, 4, 4, 6, 6, 4, 4, 8, 2};
    private static final Pattern ENTRY = Pattern.compile(
            "\\{[^{}]*?\"number\"\\s*:\\s*(\\d+)[^{}]*?\"seats\"\\s*:\\s*(\\d+)[^{}]*?\\}"
                    + "|\\{[^{}]*?\"seats\"\\s*:\\s*(\\d+)[^{}]*?\"number\"\\s*:\\s*(\\d+)[^{}]*?\\}");

    private FloorPlanFile() {
    }

    /** Returns the tables as {number, seats} pairs, creating the default file when it is missing. */
    public static List<int[]> loadOrCreate(Path file) throws IOException {
        if (!Files.exists(file)) {
            Files.writeString(file, defaultJson(), StandardCharsets.UTF_8);
        }
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    static List<int[]> parse(String json) {
        List<int[]> tables = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        Matcher m = ENTRY.matcher(json);
        while (m.find()) {
            int number = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(4));
            int seats = Integer.parseInt(m.group(2) != null ? m.group(2) : m.group(3));
            if (number < 1 || number > MAX_TABLE_NUMBER) {
                throw new IllegalArgumentException("Table number " + number + " must be between 1 and "
                        + MAX_TABLE_NUMBER + ".");
            }
            if (seats < 1 || seats > 20) {
                throw new IllegalArgumentException("Table " + number + " needs 1 to 20 seats.");
            }
            if (!seen.add(number)) {
                throw new IllegalArgumentException("Table " + number + " is listed twice.");
            }
            tables.add(new int[] {number, seats});
        }
        if (tables.isEmpty()) {
            throw new IllegalArgumentException("No tables found in the floor plan file.");
        }
        tables.sort((a, b) -> Integer.compare(a[0], b[0]));
        return tables;
    }

    private static String defaultJson() {
        StringBuilder sb = new StringBuilder("{\n  \"tables\": [\n");
        for (int i = 0; i < DEFAULT_SEATS.length; i++) {
            sb.append("    {\"number\": ").append(i + 1).append(", \"seats\": ").append(DEFAULT_SEATS[i]).append('}');
            sb.append(i < DEFAULT_SEATS.length - 1 ? ",\n" : "\n");
        }
        return sb.append("  ]\n}\n").toString();
    }
}
