package my.edu.taylors.ap.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.TextDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import my.edu.taylors.ap.trace.TraceLogger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Retrieval-Augmented Generation (RAG) over the scenario's {@code docs/} folder.
 * <p>
 * Pipeline: load .md/.txt files -> split into overlapping chunks -> embed each chunk with an
 * in-process model (all-MiniLM-L6-v2) -> keep vectors in an {@link InMemoryEmbeddingStore}.
 * <p>
 * The store is serialised to {@code runtime/embeddings.json} together with a fingerprint of
 * the docs folder. On the next start the file is re-used unless the documents changed, which
 * avoids re-embedding everything on every launch.
 */
public class KnowledgeBase {
    /** Chunking parameters: justified in Part A, A4 (600 chars / 80 overlap keeps one house
     rule or promotion intact per chunk; maxResults=3 and minScore=0.5 discard weakly
     related chunks without overwhelming the local model's prompt). */
    public static final int CHUNK_CHARS = 300;
    public static final int OVERLAP_CHARS = 50;
    public static final int MAX_RESULTS = 3;
    public static final double MIN_SCORE = 0.5;

    private final EmbeddingModel embeddingModel;
    private final InMemoryEmbeddingStore<TextSegment> store;
    private final boolean rebuilt;
    private final TraceLogger trace;

    private KnowledgeBase(EmbeddingModel embeddingModel, InMemoryEmbeddingStore<TextSegment> store,
                          boolean rebuilt, TraceLogger trace) {
        this.embeddingModel = embeddingModel;
        this.store = store;
        this.rebuilt = rebuilt;
        this.trace = trace;
    }

    /**
     * Loads the persisted store if it is still valid for {@code docsDir}, otherwise rebuilds it.
     */
    public static KnowledgeBase openOrBuild(Path docsDir, Path storeFile, TraceLogger trace) {
        EmbeddingModel model = new AllMiniLmL6V2EmbeddingModel();
        String fingerprint = fingerprint(docsDir);
        Path fingerprintFile = storeFile.resolveSibling(storeFile.getFileName() + ".sha256");
        try {
            if (Files.exists(storeFile) && Files.exists(fingerprintFile)
                    && Files.readString(fingerprintFile).trim().equals(fingerprint)) {
                return new KnowledgeBase(model, InMemoryEmbeddingStore.fromFile(storeFile), false, trace);
            }
            InMemoryEmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
            List<Document> docs = FileSystemDocumentLoader.loadDocuments(docsDir, new TextDocumentParser());
            EmbeddingStoreIngestor.builder()
                    .documentSplitter(DocumentSplitters.recursive(CHUNK_CHARS, OVERLAP_CHARS))
                    .embeddingModel(model)
                    .embeddingStore(store)
                    .build()
                    .ingest(docs);
            Files.createDirectories(storeFile.toAbsolutePath().getParent());
            store.serializeToFile(storeFile);
            Files.writeString(fingerprintFile, fingerprint);
            return new KnowledgeBase(model, store, true, trace);
        } catch (IOException e) {
            throw new UncheckedIOException("Knowledge base I/O failed", e);
        }
    }

    /** The retriever that AiServices calls before every user message. Logs each retrieval
     (the question and how many chunks matched) so B2's evidence can be pulled from the trace. */
    public ContentRetriever retriever() {
        ContentRetriever real = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store)
                .embeddingModel(embeddingModel)
                .maxResults(MAX_RESULTS)
                .minScore(MIN_SCORE)
                .build();

        return query -> {
            List<Content> results = real.retrieve(query);

            var chunks = results.stream()
                    .map(c -> Map.of(
                            "text", clip(c.textSegment().text()),
                            "score", getScore(c)))
                    .toList();

            trace.log("rag.retrieval", Map.of(
                    "query", query.text(),
                    "resultCount", results.size(),
                    "chunks", chunks));

            return results;
        };

    }
    private static Object getScore(Content c) {
        if (c.metadata() == null) {
            return "N/A";
        }
        return c.metadata().get(ContentMetadata.SCORE);
    }

    private static String clip(String s) {
        if (s == null) {
            return "";
        }
        if (s.length() > 200) {
            return s.substring(0, 197) + "...";
        }
        return s;
    }


    public boolean wasRebuilt () {
            return rebuilt;
        }

    /** SHA-256 over file names + contents of every document, in a stable order. */
    static String fingerprint(Path docsDir) {
        try (Stream<Path> files = Files.list(docsDir)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                md.update(f.getFileName().toString().getBytes(StandardCharsets.UTF_8));
                md.update(Files.readAllBytes(f));
            }
            md.update(("chunk=" + CHUNK_CHARS + "/" + OVERLAP_CHARS).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read docs folder " + docsDir, e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}