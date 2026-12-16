package my.edu.taylors.ap.scenario;

import dev.langchain4j.data.message.UserMessage;
import my.edu.taylors.ap.scenario.mine.MyKopitiamInputGuardrail;
import my.edu.taylors.ap.trace.TraceLogger;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

// MCP Bonus test the input ans
class ReceiptAppInfoGuardrailTest {
    @Test
    void receiptsFolderSentencePassesInputGuardrail() throws IOException {
        TraceLogger trace = new TraceLogger(Files.createTempDirectory("receipt"), "TEST");
        MyKopitiamInputGuardrail guardrail = new MyKopitiamInputGuardrail(trace);
        String message = "Please save my receipt"
                + MyKopitiamInputGuardrail.APP_INFO_MARKER
                + "The receipts folder for the file tool is "
                + Path.of("runtime", "exports").toAbsolutePath() + ". "
                + "Do not add these again unless the customer asks.)";

        assertTrue(guardrail.validate(UserMessage.from(message)).isSuccess(),
                "The receipts-folder App info must not be blocked: " + message);
    }
}
