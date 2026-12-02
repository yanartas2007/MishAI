package com.mishai.assistant.tools.filesystem;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class WorkspacePathsTest {
    @TempDir Path temp;
    @Test void blocksTraversalAndSymlinks() throws Exception {
        Path root = Files.createDirectory(temp.resolve("workspace")).toRealPath();
        Path secret = Files.writeString(temp.resolve("secret.txt"), "private");
        assertTrue(new ReadFileTool(root).execute(Map.of("path", "../secret.txt")).isError());
        try { Files.createSymbolicLink(root.resolve("link"), secret); }
        catch (Exception e) { assumeTrue(false, "Symlinks unavailable on this system"); }
        assertTrue(new ReadFileTool(root).execute(Map.of("path", "link")).isError());
        assertTrue(new WriteFileTool(root).execute(Map.of("path", "link", "content", "modified")).isError());
        assertEquals("private", Files.readString(secret));
    }
}
