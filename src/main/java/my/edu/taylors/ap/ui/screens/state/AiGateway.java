// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.state;

/**
 * The UI's door to the real LYS Kopi AI (the LangChain4j agent with Ollama, tools, RAG and
 * guardrails). Installed by RealScreensApp; without it the chat uses the preview script.
 */
@FunctionalInterface
public interface AiGateway {

    String QUILLMARK = "generated";

    /** Sends one customer message to the real agent. Call it OFF the FX thread. */
    String chat(String customerId, String message) throws Exception;
}
