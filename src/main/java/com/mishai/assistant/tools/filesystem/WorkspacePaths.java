package com.mishai.assistant.tools.filesystem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class WorkspacePaths {
    private WorkspacePaths() {}

    static Path resolve(Path root, String relative) throws IOException {
        Path path = Path.of(relative);
        Path resolved = root.resolve(path).normalize();
        if (path.isAbsolute() || !resolved.startsWith(root)) {
            throw new IOException("Доступ за пределы рабочей директории запрещён.");
        }
        if (Files.isSymbolicLink(root) || !root.toRealPath().equals(root)) {
            throw new IOException("Недопустимый корень рабочей директории");
        }
        Path cursor = root;
        for (Path part : root.relativize(resolved)) {
            cursor = cursor.resolve(part);
            if (Files.isSymbolicLink(cursor) || Files.exists(cursor) && !cursor.toRealPath().startsWith(root)) {
                throw new IOException("Символические ссылки и выход из рабочей директории запрещены");
            }
        }
        return resolved;
    }
}
