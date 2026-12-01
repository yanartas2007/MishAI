package com.mishai.assistant.core.instructions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AgentsMdLoader {

    private static final Logger log = LoggerFactory.getLogger(AgentsMdLoader.class);
    private static final String AGENTS_MD = "AGENTS.md";

    private final Path rootDirectory;

    public AgentsMdLoader(Path rootDirectory) {
        this.rootDirectory = rootDirectory.toAbsolutePath().normalize();
    }

    public String loadInstructionsFor(Path currentDirectory) {
        Path target = currentDirectory.toAbsolutePath().normalize();
        if (!target.startsWith(rootDirectory)) {
            log.warn("Directory {} is outside project root. Loading instructions from root only.", target);
            target = rootDirectory;
        }

        List<Path> agentsFiles = new ArrayList<>();
        Path cursor = target;

        while (cursor != null && cursor.startsWith(rootDirectory)) {
            Path agentsFile = cursor.resolve(AGENTS_MD);
            if (Files.isRegularFile(agentsFile)) {
                agentsFiles.add(agentsFile);
            }
            if (cursor.equals(rootDirectory)) {
                break;
            }
            cursor = cursor.getParent();
        }

        Collections.reverse(agentsFiles);

        StringBuilder combined = new StringBuilder();
        for (Path file : agentsFiles) {
            try {
                combined.append("--- Инструкции из: ").append(rootDirectory.relativize(file)).append(" ---\n");
                combined.append(Files.readString(file)).append("\n\n");
            } catch (IOException e) {
                log.error("Failed to read AGENTS.md at {}", file, e);
            }
        }
        return combined.toString().trim();
    }
}