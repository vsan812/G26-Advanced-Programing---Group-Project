// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.time.Duration;
import java.time.Instant;

/** "just now", "5 min ago", "2 h ago" – as used on the staff screens. */
public final class TimeAgo {

    private TimeAgo() {
    }

    public static String since(Instant then, Instant now) {
        long seconds = Math.max(0, Duration.between(then, now).getSeconds());
        if (seconds < 60) {
            return "just now";
        }
        long minutes = seconds / 60;
        if (minutes < 60) {
            return minutes + " min ago";
        }
        return (minutes / 60) + " h ago";
    }
}
