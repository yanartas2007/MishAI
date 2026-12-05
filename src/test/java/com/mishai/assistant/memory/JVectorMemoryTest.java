package com.mishai.assistant.memory;

import com.mishai.assistant.config.AssistantProperties.Memory;
import com.mishai.assistant.llm.FakeLlmGateway;
import com.mishai.assistant.memory.vector.JVectorMemory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JVectorMemoryTest {

    @TempDir
    Path temp;

    @Test
    void persistsFactsAndSearchesByVectorAfterReopening()
            throws Exception {

        var gateway = new FakeLlmGateway() {
            @Override
            public float[] embed(String model, String text) {
                return text.contains("Java")
                        ? new float[]{1, 0, 0, 0}
                        : new float[]{-1, 0, 0, 0};
            }
        };

        var config = new Memory(
                true,
                temp.resolve("index").toString(),
                "fake-embedding",
                4,
                2,
                0.8
        );

        try (var store = new JVectorMemory(gateway, config)) {
            assertTrue(store.recall("Java").isEmpty());

            store.remember("Java 21");
            store.remember("Python 3");
        }

        try (var loaded = new JVectorMemory(gateway, config)) {
            assertEquals(
                    List.of("Java 21"),
                    loaded.recall("Java")
            );

            assertEquals(
                    List.of("Python 3"),
                    loaded.recall("Python")
            );
        }
    }
}