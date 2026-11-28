package my.edu.taylors.ap.scenario.mine;

/** A previously computed quote, persisted so placeOrder can verify it against tampering (A5). */
public record StoredQuote(String quoteRef, String chatSessionId, String items, boolean dineIn, long totalSen, String issuedAt) { }