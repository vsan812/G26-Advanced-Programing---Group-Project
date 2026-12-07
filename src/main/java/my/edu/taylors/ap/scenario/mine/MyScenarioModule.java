package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.model.chat.ChatModel;
import my.edu.taylors.ap.config.GroupProfile;
import my.edu.taylors.ap.config.Scenario;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.guardrail.ScopeInputGuardrail;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.common.ScenarioModule;
import my.edu.taylors.ap.scenario.common.StructuredResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.stream.Stream;

public class MyScenarioModule implements ScenarioModule {

    private final GroupProfile profile;
    private final Path dataDir;
    private final Path runtimeDir;
    private final ChatModel model;
    private final TraceLogger trace;
    private final Clock clock;

    private final MyKopitiamRules rules;
    private final MyKopitiamService service;
    private final MyKopitiamTools tools;
    private final JsonStore<OrderRecord> orders;

    public MyScenarioModule(GroupProfile profile, Path dataDir, Path runtimeDir, ChatModel model,
                            TraceLogger trace, Clock clock) throws DataAccessException {
        this.profile = profile;
        this.dataDir = dataDir;
        this.runtimeDir = runtimeDir;
        this.model = model;
        this.trace = trace;
        this.clock = clock;

        this.rules = MyKopitiamRules.from(profile);

        JsonStore<MenuItem> menuStore = JsonStore.of(dataDir.resolve("menu.json"), MenuItem.class);
        List<MenuItem> menu = menuStore.findAll();
        this.service = new MyKopitiamService(menu, rules, clock);

        this.orders = JsonStore.of(runtimeDir.resolve("orders.json"), OrderRecord.class);
        JsonStore<StoredQuote> quotes = JsonStore.of(runtimeDir.resolve("quotes.json"), StoredQuote.class);
        this.tools = new MyKopitiamTools(service, orders, quotes, clock);
    }

    private void cleanupOldMemoryFiles(Path memoryDir) {
        if (!Files.exists(memoryDir)) {
            return;
        }

        LocalDate today = LocalDate.now();
        List<String> deleted = new ArrayList<>();

        try (Stream<Path> files = Files.list(memoryDir)) {
            files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> {
                        try {
                            Instant lastModified = Files.getLastModifiedTime(p).toInstant();
                            LocalDate fileDate = lastModified.atZone(ZoneId.systemDefault()).toLocalDate();
                            if (fileDate.isBefore(today)) {
                                Files.deleteIfExists(p);
                                deleted.add(p.getFileName().toString());
                            }
                        } catch (IOException ignored) {
                            // a single bad file shouldn't stop the cleaning or crash startup
                        }
                    });
        } catch (IOException ignored) {
            // never let it block the app from starting
        }

        if (!deleted.isEmpty()) {
            trace.log("memory.cleanup", Map.of(
                    "deletedCount", deleted.size(),
                    "deletedFiles", deleted));
        }
    }

    @Override
    public Scenario scenario() {
        return profile.scenario();
    }

    @Override
    public List<Object> tools() {
        List<Object> all = new ArrayList<>();
        all.add(tools);
        return all;
    }

    @Override
    public List<InputGuardrail> inputGuardrails() {
        return List.of(new ScopeInputGuardrail(trace));
    }

    @Override
    public List<OutputGuardrail> outputGuardrails() {
        return List.of(
                new MyOutputGuardrail(trace),
                new AllergenHonestyGuardrail(trace),
                new OrderConfirmationGuardrail(trace, orders)
        );
    }

    @Override
    public String structuredActionLabel() {
        return "Extract order";
    }

    @Override
    public String defaultUserId() {
        return UUID.randomUUID().toString();
    }

    @Override
    public List<Path> dataFiles() {
        return List.of(
                runtimeDir.resolve("orders.json"),
                runtimeDir.resolve("quotes.json"),
                dataDir.resolve("menu.json")
        );
    }

    @Override
    public StructuredResult runStructured(String userId, String userText) throws RuleViolationException {
        throw new RuleViolationException("TODO", "Structured output is not implemented yet (Part B, task B3).");
    }
}