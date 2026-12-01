package com.mishai.assistant.tools.filesystem;

import com.mishai.assistant.tools.Tool;
import com.mishai.assistant.tools.ToolDefinition;
import com.mishai.assistant.tools.ToolResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class EditFileTool implements Tool {

    private final Path rootDirectory;

    public EditFileTool(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "edit_file",
                "Редактирует файл, заменяя первое вхождение 'oldText' на 'newText'. Путь указывается относительно корня проекта.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "path", Map.of("type", "string", "description", "Путь к файлу"),
                                "oldText", Map.of("type", "string", "description", "Текст, который нужно заменить"),
                                "newText", Map.of("type", "string", "description", "Новый текст")
                        ),
                        "required", new String[]{"path", "oldText", "newText"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        String relativePath = (String) arguments.get("path");
        String oldText = (String) arguments.get("oldText");
        String newText = (String) arguments.get("newText");
        if (relativePath == null || oldText == null || newText == null) {
            return ToolResult.error("Параметры 'path', 'oldText' и 'newText' обязательны.");
        }

        try {
            Path resolvedPath = rootDirectory.resolve(relativePath).normalize();
            if (!resolvedPath.startsWith(rootDirectory)) {
                return ToolResult.error("Доступ за пределы рабочей директории запрещён.");
            }
            String content = Files.readString(resolvedPath);
            if (!content.contains(oldText)) {
                return ToolResult.error("Текст для замены не найден в файле '" + relativePath + "'.");
            }
            String updatedContent = content.replaceFirst(java.util.regex.Pattern.quote(oldText), newText);
            Files.writeString(resolvedPath, updatedContent);
            return ToolResult.ok("Файл успешно отредактирован: " + relativePath);
        } catch (IOException e) {
            return ToolResult.error("Не удалось отредактировать файл '" + relativePath + "': " + e.getMessage());
        }
    }
}