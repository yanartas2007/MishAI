package com.mishai.assistant.tools.filesystem;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class ReadFileTool implements Tool {

    private final Path rootDirectory;

    public ReadFileTool(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "read_file",
                "Читает содержимое указанного файла. Путь указывается относительно корня проекта.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of("type", "string", "description", "Путь к файлу")
                        ),
                        "required", new String[]{"path"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        String relativePath = (String) arguments.get("path");
        if (relativePath == null || relativePath.isBlank()) {
            return ToolResult.error("Параметр 'path' обязателен.");
        }

        try {
            Path resolvedPath = rootDirectory.resolve(relativePath).normalize();
            if (!resolvedPath.startsWith(rootDirectory)) {
                return ToolResult.error("Доступ за пределы рабочей директории запрещён.");
            }
            String content = Files.readString(resolvedPath);
            return ToolResult.ok(content);
        } catch (IOException e) {
            return ToolResult.error("Не удалось прочитать файл '" + relativePath + "': " + e.getMessage());
        }
    }
}