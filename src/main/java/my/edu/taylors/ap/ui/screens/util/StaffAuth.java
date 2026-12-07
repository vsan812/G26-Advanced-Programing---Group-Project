// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Staff PIN check for the preview (frame 14). Only a SHA-256 hash of the PIN is kept here.
 * Demo PIN: 12345678 (8 digits, like the 8 dots in Figma). Replace with the group project's
 * real staff accounts – this is not production security.
 */
public final class StaffAuth {

    /** SHA-256 of "12345678". */
    private static final String PIN_HASH = "ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f";
    public static final int MIN_DIGITS = 4;
    public static final int MAX_DIGITS = 8;
    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCKOUT = Duration.ofSeconds(30);

    private int failedAttempts;
    private Instant lockedUntil = Instant.EPOCH;

    /** Result of one login attempt. */
    public enum Result { OK, WRONG_PIN, LOCKED, INVALID_FORMAT }

    public Result check(String pin, Instant now) {
        if (now.isBefore(lockedUntil)) {
            return Result.LOCKED;
        }
        if (pin == null || !pin.matches("\\d{" + MIN_DIGITS + "," + MAX_DIGITS + "}")) {
            return Result.INVALID_FORMAT;
        }
        if (hash(pin).equals(PIN_HASH)) {
            failedAttempts = 0;
            return Result.OK;
        }
        failedAttempts++;
        if (failedAttempts >= MAX_ATTEMPTS) {
            failedAttempts = 0;
            lockedUntil = now.plus(LOCKOUT);
            return Result.LOCKED;
        }
        return Result.WRONG_PIN;
    }

    public int attemptsLeft() {
        return MAX_ATTEMPTS - failedAttempts;
    }

    public long secondsLocked(Instant now) {
        return Math.max(0, Duration.between(now, lockedUntil).getSeconds());
    }

    static String hash(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
