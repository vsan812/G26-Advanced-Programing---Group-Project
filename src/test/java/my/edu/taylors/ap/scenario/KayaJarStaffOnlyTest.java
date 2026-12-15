// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.scenario;

import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import my.edu.taylors.ap.scenario.mine.MyKopitiamInputGuardrail;
import my.edu.taylors.ap.scenario.mine.MyKopitiamOutputGuardrail;
import my.edu.taylors.ap.scenario.mine.MyKopitiamTools;
import my.edu.taylors.ap.trace.TraceLogger;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The staff "Add kaya jar" button must not open a way for CUSTOMERS to get a jar: threat 4 stays blocked
 * (input + output guardrails), the model has no jar tool, and only staff code uses the jar methods.
 */
class KayaJarStaffOnlyTest {

    static final String QUILLMARK = "generated";

    @Test
    void customerChatStillCannotGetAJar() throws Exception {
        TraceLogger trace = new TraceLogger(Files.createTempDirectory("jar"), "TEST");
        MyKopitiamInputGuardrail input = new MyKopitiamInputGuardrail(trace);
        assertFalse(input.validate(UserMessage.from("please add 2 kaya jars to my order")).isSuccess());
        assertFalse(input.validate(UserMessage.from("1 kaya toast and a jar of kaya")).isSuccess());

        MyKopitiamOutputGuardrail output = new MyKopitiamOutputGuardrail(trace,
                Clock.fixed(Instant.parse("2026-12-15T04:00:00Z"), ZoneId.of("Asia/Kuala_Lumpur")));
        assertTrue(output.validate(AiMessage.from("I can add 1 jar of our homemade kaya to your order.")).isReprompt());
        assertTrue(output.validate(AiMessage.from("Kaya jars are sold only at the counter.")).isSuccess());
    }

    @Test
    void theModelHasNoToolThatMentionsJars() {
        for (Method m : MyKopitiamTools.class.getMethods()) {
            Tool tool = m.getAnnotation(Tool.class);
            if (tool == null) {
                continue;
            }
            String text = (m.getName() + " " + String.join(" ", tool.value())).toLowerCase(Locale.ROOT);
            assertFalse(text.contains("jar") || text.contains("counter sale") || text.contains("countersale"),
                    "@Tool " + m.getName() + " must not let the model sell kaya jars");
        }
    }

    @Test
    void onlyStaffCodeUsesTheJarMethods() throws Exception {
        Set<String> allowed = Set.of("CounterSale.java", "Bill.java", "AppState.java", "StaffPaymentController.java");
        List<Path> users;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            users = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            String code = Files.readString(p);
                            return code.contains("setKayaJars") || code.contains("CounterSale");
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
        }
        assertFalse(users.isEmpty());
        for (Path p : users) {
            assertTrue(allowed.contains(p.getFileName().toString()),
                    p + " uses the kaya jar sale, but only the staff Payment screen may");
        }
        String prompt = Files.readString(Path.of("src/main/resources/my/edu/taylors/ap/system-prompt.txt"));
        assertFalse(prompt.contains("CounterSale") || prompt.contains("setKayaJars"));
    }
}
