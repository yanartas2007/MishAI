package com.mishai.assistant.tools.filesystem;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ListDirectoryTool implements Tool {

    private final Path rootDirectory;
    private static final int MAX_DEPTH = 5;

    public ListDirectoryTool(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "list_directory",
                "Отображает иерархическую структуру директории в виде дерева. Позволяет агенту осмотреться в рабочей директории.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of("type", "string", "description", "Путь к директории относительно рабочей директории. По умолчанию корень."))
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        String relativePath = (String) arguments.getOrDefault("path", ".");
        try {
            Path startPath = WorkspacePaths.resolve(rootDirectory, relativePath);
            if (!Files.isDirectory(startPath)) {
                return ToolResult.error("Указанный путь не является директорией: " + relativePath);
            }

            StringBuilder tree = new StringBuilder();
            tree.append(rootDirectory.relativize(startPath)).append("/\n");
            Files.walkFileTree(startPath, java.util.EnumSet.noneOf(FileVisitOption.class), MAX_DEPTH, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (!dir.equals(startPath)) {
                        tree.append("  ".repeat(startPath.relativize(dir).getNameCount() - 1))
                                .append(dir.getFileName()).append("/\n");
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    tree.append("  ".repeat(startPath.relativize(file).getNameCount() - 1))
                            .append(file.getFileName()).append("\n");
                    return FileVisitResult.CONTINUE;
                }
            });
            return ToolResult.ok(tree.toString());
        } catch (IOException e) {
            return ToolResult.error("Ошибка при чтении директории: " + e.getMessage());
        }
    }
}