// AI-ASSISTED: Claude Code, 2026-12-16
package my.edu.taylors.ap.ui.screens.controller;

import my.edu.taylors.ap.ui.screens.model.SentOrder;
import my.edu.taylors.ap.ui.screens.state.AppState;
import my.edu.taylors.ap.ui.screens.util.KopiAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MCP bonus "Save my receipt" chip: it shows only with an own, not cancelled order, and sends
 * "save my receipt for <id>" through the normal chat routing, so the AI (not the app) writes the file.
 */
class ReceiptChipTest {

    static final String QUILLMARK = "generated";

    private final AppState state = AppState.get();
    private final KopiAssistant assistant = new KopiAssistant(state);
    private final List<String> placed = new ArrayList<>();

    @BeforeEach
    void freshCustomer() {
        state.resetCustomer();
        state.setDineIn(false);                          // takeaway: no table, no data file (no gateway in tests)
        state.installAi((customer, message) -> "ok");    // a fake AI: only the routing is tested, nothing is sent
    }

    @AfterEach
    void cleanUp() {
        state.installAi(null);
        state.setAwaitingAllergyCheck(false);
        for (String id : placed) {                       // the shared state must not keep open test orders
            state.findSentOrder(id).filter(o -> !o.isCancelled()).ifPresent(o -> state.cancelOrder(id, Instant.now()));
        }
        state.setDineIn(true);
        state.resetCustomer();
    }

    private String sendTakeaway() {
        assertTrue(state.addToCart(state.findById("teh-tarik").orElseThrow(), 1));
        SentOrder sent = state.placeOrder(Instant.now());
        placed.add(sent.id());
        return sent.id();
    }

    @Test
    void hiddenWithoutAnOrder() {
        assertEquals(Optional.empty(), ChatPanelController.latestOwnOrderId(state));
        assertEquals(Optional.empty(), ChatPanelController.receiptChipRequest(state, assistant));
    }

    @Test
    void sendsTheLatestOwnOrderIdThroughTheAiPath() {
        sendTakeaway();
        String newest = sendTakeaway();
        Optional<String> request = ChatPanelController.receiptChipRequest(state, assistant);
        assertEquals(Optional.of("save my receipt for " + newest), request);
        assertTrue(ChatPanelController.routesToAi(state, assistant, request.get()), "must go to the AI, not KopiAssistant");
    }

    @Test
    void cancelledOrdersAreSkipped() {
        String first = sendTakeaway();
        String second = sendTakeaway();
        state.cancelOrder(second, Instant.now());
        assertEquals(Optional.of(first), ChatPanelController.latestOwnOrderId(state));
        state.cancelOrder(first, Instant.now());
        assertEquals(Optional.empty(), ChatPanelController.receiptChipRequest(state, assistant));
    }

    @Test
    void anotherCustomersOrderDoesNotCount() {
        sendTakeaway();
        state.resetCustomer();                           // next customer: new chat session
        state.setDineIn(false);
        assertEquals(Optional.empty(), ChatPanelController.latestOwnOrderId(state));
    }

    @Test
    void hiddenWhenTheTextWouldNotReachTheAi() {
        sendTakeaway();
        state.installAi(null);                           // offline: KopiAssistant would answer, no file tool
        assertEquals(Optional.empty(), ChatPanelController.receiptChipRequest(state, assistant));
        state.installAi((customer, message) -> "ok");
        state.setAwaitingAllergyCheck(true);             // the allergy question would read it as an answer
        assertEquals(Optional.empty(), ChatPanelController.receiptChipRequest(state, assistant));
    }
}
