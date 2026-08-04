import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

public class FileUtil {

    public static byte[] read(Path path) throws IOException {
        return Files.readAllBytes(path);
    }

    public static void write(Path path, byte[] data) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.write(path, data);
    }

    public static void copyFile(Path src, Path dest) throws IOException {
        if (dest.getParent() != null) {
            Files.createDirectories(dest.getParent());
        }
        Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void delete(Path path) throws IOException {
        Files.deleteIfExists(path);
    }

    public static List<String> listAllFiles(Path root, Set<String> excludeDirs) throws IOException {
        List<String> result = new ArrayList<>();
        if (!Files.exists(root)) return result;
        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(Files::isRegularFile).forEach(p -> {
                Path rel = root.relativize(p);
                boolean excluded = false;
                for (Path part : rel) {
                    if (excludeDirs.contains(part.toString())) { excluded = true; break; }
                }
                if (!excluded) result.add(rel.toString().replace("\\", "/"));
            });
        }
        return result;
    }

    public static String normalize(String path) {
        return path.replace("\\", "/");
    }
}
