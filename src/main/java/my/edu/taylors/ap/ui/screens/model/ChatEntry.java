// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.util.List;

/**
 * One item in the LYS Kopi AI conversation (Figma frames 5–10). The log lives in AppState,
 * so the chat survives switching between the Menu and Order pages.
 * When the real agent replaces KopiAssistant, map its tool results onto these entries.
 */
public sealed interface ChatEntry {

    /** Customer bubble (dark, right). */
    record User(String text) implements ChatEntry {
    }

    /** LYS Kopi AI bubble; {@code **text**} is shown bold. */
    record Bot(String markup) implements ChatEntry {
    }

    /** "⚙ LYS Kopi AI used 3 tools" chip; click shows the tool names. */
    record Tools(List<String> toolNames) implements ChatEntry {
        public Tools {
            toolNames = List.copyOf(toolNames);
        }
    }

    /** "KOPI AI SUGGESTS" list of dish cards (frame 5). */
    record Suggestions(List<String> itemIds) implements ChatEntry {
        public Suggestions {
            itemIds = List.copyOf(itemIds);
        }
    }

    /** "📋 2× Teh Tarik (less sugar), 1× Roti Canai RM8.00 [View]" pill (frame 6). */
    record OrderPill(List<CartLine> lines, long totalSen, int sentCountWhenShown) implements ChatEntry {
        public OrderPill {
            lines = List.copyOf(lines);
        }
    }

    /** "Does anyone have a food allergy?" chips (frame 8). */
    record AllergyQuestion(List<String> options, boolean beforeSending) implements ChatEntry {
        public AllergyQuestion {
            options = List.copyOf(options);
        }
    }

    /** "Check your order ✨" card with Edit / Send to kitchen (frame 9). */
    record CheckOrder(OrderDraft preview, int cartVersion, int sentCountWhenShown) implements ChatEntry {
    }

    /** "Promotions and house rules" card, opened by the gift button next to the message box. */
    record HouseRules() implements ChatEntry {
    }

    /** "Order sent! 🎉" card with the cancel countdown (frame 10). */
    record OrderSent(String orderId) implements ChatEntry {
    }
}
