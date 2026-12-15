// AI-ASSISTED: Claude Code, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-13
// AI-ASSISTED: Claude, 2026-12-14
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import my.edu.taylors.ap.config.GroupProfile;
import my.edu.taylors.ap.config.Scenario;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.common.ScenarioModule;
import my.edu.taylors.ap.scenario.common.StructuredResult;
import my.edu.taylors.ap.trace.TraceLogger;
import my.edu.taylors.ap.ui.screens.state.AppState;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
    private final OrderExtractor extractor;   // B3: one-shot text -> OrderRequest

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

        cleanupOldMemoryFiles(runtimeDir.resolve("memory"));   // NEW: wipe stale chat memory on startup


        // B3: built once here, reused for every structured-extraction call.
        this.extractor = AiServices.builder(OrderExtractor.class)
                .chatModel(model)
                .build();
    }

    private void cleanupOldMemoryFiles(Path memoryDir) {
        if (!Files.exists(memoryDir)) {
            return;
        }

        Path marker = memoryDir.resolve(".last-cleanup");
        LocalDate today = LocalDate.now(clock);

        try {
            if (Files.exists(marker)) {
                LocalDate lastRun = LocalDate.parse(Files.readString(marker).trim());
                if (!lastRun.isBefore(today)) {
                    return; // already cleaned today, e.g. app restarted twice this morning
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // unreadable/corrupt marker: fall through and clean anyway
        }

        List<String> deleted = new ArrayList<>();
        try (Stream<Path> files = Files.list(memoryDir)) {
            files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                            deleted.add(p.getFileName().toString());
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }

        try {
            Files.writeString(marker, today.toString());
        } catch (IOException ignored) {
        }

        if (!deleted.isEmpty()) {
            trace.log("memory.cleanup", Map.of("deletedCount", deleted.size(), "deletedFiles", deleted));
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
        return List.of(new MyKopitiamInputGuardrail(trace));
    }

    @Override
    public List<OutputGuardrail> outputGuardrails() {
        return List.of(
                new MyKopitiamItemCodeGuardrail(trace, service),     // B7: wrong item codes (first: its rewrite gives the right code)
                new MyKopitiamOutputGuardrail(trace, clock),
                new MyKopitiamAllergenHonestyGuardrail(trace),
                new MyKopitiamOrderConfirmationGuardrail(trace, orders)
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

    /**
     * B3: one-shot extraction + validation + human-in-the-loop commit.
     * <p>
     * 1) extractor.extract(userText)   - the LLM translates free text into an OrderRequest POJO.
     *    No tools, no conversation: just "read this sentence, produce JSON in this shape".
     * 2) service.quote(...)            - the SAME deterministic house rules validate it. The POJO
     *    is untrusted: this throws UnknownMenuItemException / ItemUnavailableException /
     *    InvalidQuantityException / RushHourLimitException exactly like the chat path does.
     * 3) commit (a Callable)           - built but NOT run yet. Reuses the SAME tools.quoteOrder()
     *    and tools.placeOrder() methods the chat path uses, so there is exactly one place that
     *    writes orders.json. It only runs if/when the UI calls commit.call() after the customer
     *    clicks "OK" on the confirm dialog.
     */
    @Override
    public StructuredResult runStructured(String userId, String userText) throws RuleViolationException {
        // The extractor bypasses the agent, so run the same input guardrails here first (they log guardrail.input).
        for (InputGuardrail guard : inputGuardrails()) {
            InputGuardrailResult checked = guard.validate(UserMessage.from(userText == null ? "" : userText));
            if (!checked.isSuccess()) {
                String why = checked.failures().isEmpty() ? null : checked.failures().get(0).message();
                throw new MyKopitiamExceptions.InputBlockedException(why == null || why.isBlank()
                        ? "Sorry, I can't help with that message. Please rephrase it." : why);
            }
        }
        OrderRequest request = extractor.extract(menuListing(), userText);

        trace.log("structured.extract", Map.of(
                "user", userId,
                "lines", request.lines().size(),
                "dineIn", request.dineIn()));

        for (OrderRequest.OrderLine line : request.lines()) {
            if ("NONE".equalsIgnoreCase(line.itemCode())) {
                trace.log("structured.unmatched", Map.of("user", userId));
                throw new RuleViolationException("MATCH",
                        "Sorry, I couldn't find that on our menu. Could you check our menu and try again"
                                + " with the exact dish name?");
            }
        }

        Quote quote = service.quote(request.lines(), request.dineIn());
        String summary = quote.describe();

        Callable<String> commit = () -> {
            String tableArg = resolveTableArgument(request);
            String itemsText = toItemsText(request.lines());
            tools.quoteOrder(userId, itemsText, request.dineIn());
            return tools.placeOrder(userId, tableArg);
        };

        return new StructuredResult(summary, commit);
    }

    /** Converts OrderRequest.OrderLine list back into "D01x2,F03x1:note" for quoteOrder(). */
    private static String toItemsText(List<OrderRequest.OrderLine> lines) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            OrderRequest.OrderLine l = lines.get(i);
            if (i > 0) {
                sb.append(",");
            }
            sb.append(l.itemCode()).append("x").append(l.quantity());
            if (l.note() != null && !l.note().isBlank()) {
                sb.append(":").append(l.note().trim());
            }
        }
        return sb.toString();
    }

    /** "D01 - Teh Tarik - RM2.80\nF03 - Roti Canai - RM2.50\n..." for the extractor's prompt. */
    private String menuListing() {
        StringBuilder sb = new StringBuilder();
        for (MenuItem item : service.menu()) {
            if (!item.available()) {
                continue;   // don't offer sold-out items to the extractor
            }
            sb.append(item.code()).append(" - ").append(item.name())
                    .append(" - RM").append(String.format("%.2f", item.priceSen() / 100.0))
                    .append("\n");
        }
        return sb.toString();
    }

    /** placeOrder() wants "8" or "TAKEAWAY" - decide which, from what the model extracted. */
    private static String resolveTableArgument(OrderRequest request) throws RuleViolationException {
        if (!request.dineIn()) {
            return "TAKEAWAY";
        }
        String table = request.tableNumber() == null ? "" : request.tableNumber().trim();
        if (table.isEmpty() && AppState.get().isDineIn() && AppState.get().getTableNo() > 0) {
            table = String.valueOf(AppState.get().getTableNo());
        }
        if (table.isEmpty()) {
            throw new RuleViolationException("TABLE",
                    "Please mention your table number in the order text, e.g. '...dine in at table 6'.");
        }
        return table;
    }

}