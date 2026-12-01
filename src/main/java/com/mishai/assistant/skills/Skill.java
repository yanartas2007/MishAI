package com.mishai.assistant.skills;

import java.nio.file.Path;
import java.util.Map;

public record Skill(
        String name,
        String description,
        Path skillDirectory,
        Map<String, Object> metadata
) {}