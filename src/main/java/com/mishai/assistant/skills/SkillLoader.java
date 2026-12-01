package com.mishai.assistant.skills;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class SkillLoader {

    private static final Logger log = LoggerFactory.getLogger(SkillLoader.class);
    private static final String SKILLS_DIR = "skills";
    private static final String SKILL_MD = "SKILL.md";

    private final Path rootDirectory;

    public SkillLoader(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    public Map<String, Skill> loadSkills() {
        Map<String, Skill> skills = new HashMap<>();
        Path skillsPath = rootDirectory.resolve(SKILLS_DIR);
        if (!Files.isDirectory(skillsPath)) {
            log.warn("Skills directory not found: {}", skillsPath);
            return skills;
        }

        try (Stream<Path> paths = Files.walk(skillsPath, 2)) { // Глубина 2: skills/<skill-name>/SKILL.md
            List<Path> skillFiles = paths
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equals(SKILL_MD))
                    .toList();

            for (Path skillFile : skillFiles) {
                try {
                    Skill skill = parseSkillFile(skillFile);
                    if (skill != null) {
                        skills.put(skill.name(), skill);
                        log.info("Loaded skill: {} from {}", skill.name(), skill.skillDirectory());
                    }
                } catch (Exception e) {
                    log.error("Failed to parse skill file: {}", skillFile, e);
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan skills directory", e);
        }
        return skills;
    }

    @SuppressWarnings("unchecked")
    private Skill parseSkillFile(Path skillFile) throws IOException {
        String content = Files.readString(skillFile);
        String[] parts = content.split("---", 3);
        if (parts.length < 3) {
            log.warn("SKILL.md has no valid frontmatter: {}", skillFile);
            return null;
        }

        String frontmatterYaml = parts[1].trim();
        String markdownBody = parts[2].trim();

        Yaml yaml = new Yaml();
        Map<String, Object> frontmatter = yaml.load(frontmatterYaml);
        String name = (String) frontmatter.get("name");
        String description = (String) frontmatter.get("description");

        if (name == null || description == null) {
            log.warn("SKILL.md missing required fields 'name' or 'description': {}", skillFile);
            return null;
        }
        if (!name.matches("[a-z0-9-]+") || name.startsWith("-") || name.endsWith("-") || name.contains("--")) {
            log.warn("Invalid skill name '{}' in {}", name, skillFile);
            return null;
        }
        Path skillDir = skillFile.getParent();
        if (!skillDir.getFileName().toString().equals(name)) {
            log.warn("Skill name '{}' does not match directory name '{}' in {}", name, skillDir.getFileName(), skillFile);
            return null;
        }

        frontmatter.put("_body", markdownBody);
        return new Skill(name, description, skillDir, frontmatter);
    }
}