package com.mishai.assistant.memory.vector;

import com.mishai.assistant.config.AssistantProperties.Memory;
import com.mishai.assistant.llm.LlmGateway;
import com.mishai.assistant.memory.LongTermMemory;
import dev.langchain4j.community.store.embedding.jvector.JVectorEmbeddingStore;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import java.io.IOException;
import java.nio.file.*;
import java.util.List;

public class JVectorMemory implements LongTermMemory, AutoCloseable {
    private final LlmGateway gateway;
    private final Memory config;
    private final JVectorEmbeddingStore store;
    private final Path path;
    private boolean closed;

    public JVectorMemory(LlmGateway gateway, Memory config) throws IOException {
        this.gateway = gateway;
        this.config = config;
        path = Path.of(config.path()).toAbsolutePath().normalize();
        Files.createDirectories(path.getParent());
        // Never mix vectors from different embedding models or dimensions.
        Path signature = Path.of(path + ".model");
        String expected = config.embeddingModel() + "\n" + config.dimension();
        if (Files.exists(signature)) {
            if (!Files.readString(signature).equals(expected)) throw new IOException("Embedding model changed; choose another memory path");
        } else {
            if (Files.exists(Path.of(path + ".graph")) || Files.exists(Path.of(path + ".metadata")))
                throw new IOException("Memory index has no model signature");
            Files.writeString(signature, expected, StandardOpenOption.CREATE_NEW);
        }
        if (Files.exists(Path.of(path + ".graph")) != Files.exists(Path.of(path + ".metadata")))
            throw new IOException("Incomplete memory index; restore both files or choose another path");
        store = JVectorEmbeddingStore.builder().dimension(config.dimension()).persistencePath(path.toString()).build();
    }

    @Override public synchronized void remember(String text) {
        ensureOpen();
        if (text == null || text.isBlank()) return;
        store.add(embed(text), TextSegment.from(text));
        store.save();
    }

    @Override public synchronized List<String> recall(String query) {
        ensureOpen();
        if (query == null || query.isBlank() || !Files.exists(Path.of(path + ".metadata"))) return List.of();
        var result = store.search(EmbeddingSearchRequest.builder().queryEmbedding(embed(query))
                .maxResults(config.topK()).minScore(config.minScore()).build());
        return result.matches().stream().filter(m -> m.embedded() != null).map(m -> m.embedded().text()).distinct().toList();
    }

    private Embedding embed(String text) {
        float[] vector = gateway.embed(config.embeddingModel(), text);
        if (vector.length != config.dimension()) throw new IllegalArgumentException("Unexpected embedding dimension: " + vector.length);
        double norm = 0;
        for (float value : vector) {
            if (!Float.isFinite(value)) throw new IllegalArgumentException("Invalid embedding");
            norm += (double) value * value;
        }
        if (norm == 0) throw new IllegalArgumentException("Zero embedding");
        float[] normalized = vector.clone();
        for (int i = 0; i < normalized.length; i++) normalized[i] /= (float) Math.sqrt(norm);
        return Embedding.from(normalized);
    }
    @Override
    public synchronized void close() {
        if (!closed) {
            store.removeAll();
            closed = true;
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Memory is closed");
        }
    }
}
