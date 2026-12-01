import com.mishai.assistant.skills.Skill;
import com.mishai.assistant.skills.SkillLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SkillLoaderTest {
    @TempDir
    Path tempDir;

    @Test
    void loadsValidSkill() throws IOException {
        Path skillDir = tempDir.resolve("skills/my-skill");
        Files.createDirectories(skillDir);
        Files.writeString(skillDir.resolve("SKILL.md"), """
                ---
                name: my-skill
                description: A test skill.
                ---
                Body
                """);
        SkillLoader loader = new SkillLoader(tempDir);
        Map<String, Skill> skills = loader.loadSkills();
        assertThat(skills).containsKey("my-skill");
        assertThat(skills.get("my-skill").description()).isEqualTo("A test skill.");
    }
}