package com.mishai.assistant.skills;

import com.mishai.assistant.tools.*;
import java.util.Map;

public class SkillInstructionTool implements Tool {
    private final Map<String, Skill> skills;

    public SkillInstructionTool(Map<String, Skill> skills) {
        this.skills = Map.copyOf(skills);
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "load_skill",
                "Загружает инструкцию навыка по имени. Вызывай перед использованием навыка, чтобы узнать правила.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "name", Map.of("type", "string", "description", "Имя навыка")
                        ),
                        "required", new String[]{"name"}
                )
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        Object name = arguments.get("name");
        if (!(name instanceof String skillName) || skillName.isBlank()) {
            return ToolResult.error("Параметр 'name' обязателен");
        }
        Skill skill = skills.get(skillName);
        if (skill == null) {
            return ToolResult.error("Навык не найден: " + skillName
                    + ". Доступны: " + String.join(", ", skills.keySet()));
        }
        Object body = skill.metadata().get("_body");
        if (body == null || body.toString().isBlank()) {
            return ToolResult.error("У навыка " + skillName + " нет тела инструкции");
        }
        return ToolResult.ok("Инструкция навыка " + skillName + ":\n\n" + body);
    }
}