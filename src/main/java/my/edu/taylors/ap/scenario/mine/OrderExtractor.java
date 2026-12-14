// AI-ASSISTED: Claude, 2026-12-11
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * STRUCTURED OUTPUT (B3): a one-shot AI Service that turns free text into an OrderRequest.
 * No tools, no memory, no conversation - just text in, validated-shape JSON out (parsed by
 * LangChain4j into the record above). The menu is passed in so the model can look up real
 * item codes instead of guessing them. The result is still UNTRUSTED until MyKopitiamService
 * validates it - the model can still pick the wrong code even with the menu in front of it.
 */
public interface OrderExtractor {

    @UserMessage("""
            Here is the kopitiam's menu (code - name - price):
            {{menu}}

            Extract the customer's order from this message: {{text}}

            Match each item the customer mentions to the closest menu item by NAME, then use
            that item's code. Never invent a code that is not in the menu above.

            If an item the customer asks for does NOT clearly match any menu item above (for
            example, a dish that sounds different from everything on the menu), use the exact
            code "NONE" for that line instead of guessing a different real item.
            """)
    OrderRequest extract(@V("menu") String menu, @V("text") String text);
}