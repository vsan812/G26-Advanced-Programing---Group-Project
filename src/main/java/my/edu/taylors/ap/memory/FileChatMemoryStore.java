package my.edu.taylors.ap.memory;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists each user's conversation in its own JSON file: {@code runtime/memory/<userId>.json}.
 * <p>
 * LangChain4j calls {@link #updateMessages} after every exchange with the FULL current window
 * of messages (MessageWindowChatMemory evicts old ones first), so this store simply overwrites
 * the file. Restarting the app restores the conversation.
 */
public class FileChatMemoryStore implements ChatMemoryStore {

    private final Path dir;

    public FileChatMemoryStore(Path dir) {
        this.dir = dir;
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create memory directory " + dir, e);
        }
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        Path file = fileFor(memoryId);
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return new ArrayList<>(ChatMessageDeserializer.messagesFromJson(json));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read memory for " + memoryId, e);
        } catch (RuntimeException e) {
            // Corrupted file: keep a copy for the failure catalogue, then start a fresh conversation.
            quarantine(file);
            return new ArrayList<>();
        }
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        Path file = fileFor(memoryId);
        try {
            Path tmp = Files.createTempFile(dir, "mem", ".tmp");
            Files.writeString(tmp, ChatMessageSerializer.messagesToJson(messages), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save memory for " + memoryId, e);
        }
    }

    @Override
    public void deleteMessages(Object memoryId) {
        try {
            Files.deleteIfExists(fileFor(memoryId));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete memory for " + memoryId, e);
        }
    }

    /** Maps a memory id to a safe file name (prevents path traversal such as "../../x"). */
    Path fileFor(Object memoryId) {
        String safe = String.valueOf(memoryId).replaceAll("[^A-Za-z0-9_-]", "_");
        if (safe.isBlank()) {
            safe = "default";
        }
        return dir.resolve(safe + ".json");
    }

    private void quarantine(Path file) {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt-" + System.currentTimeMillis()),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // best effort
        }
    }
}
