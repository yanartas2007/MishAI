package com.mishai.assistant.tools.filesystem;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class WriteFileTool implements Tool {

    private final Path rootDirectory;

    public WriteFileTool(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "write_file",
                "Создаёт новый или полностью перезаписывает существующий файл. Путь указывается относительно корня проекта.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of("type", "string", "description", "Путь к файлу"),
                                "content", Map.of("type", "string", "description", "Содержимое для записи")
                        ),
                        "required", new String[]{"path", "content"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        String relativePath = (String) arguments.get("path");
        String content = (String) arguments.get("content");
        if (relativePath == null || content == null) {
            return ToolResult.error("Параметры 'path' и 'content' обязательны.");
        }

        try {
            Path resolvedPath = rootDirectory.resolve(relativePath).normalize();
            if (!resolvedPath.startsWith(rootDirectory)) {
                return ToolResult.error("Доступ за пределы рабочей директории запрещён.");
            }
            if (resolvedPath.getParent() != null) {
                Files.createDirectories(resolvedPath.getParent());
            }
            Files.writeString(resolvedPath, content);
            return ToolResult.ok("Файл успешно записан: " + relativePath);
        } catch (IOException e) {
            return ToolResult.error("Не удалось записать файл '" + relativePath + "': " + e.getMessage());
        }
    }
}