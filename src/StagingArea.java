import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public class StagingArea {

    private final Map<String, String> stagedFiles; // path -> hash
    private final Path indexFile;

    public StagingArea(Path indexFile) {
        this.indexFile = indexFile;
        this.stagedFiles = new LinkedHashMap<>();
    }

    public static StagingArea load(Path indexFile) throws IOException {
        StagingArea area = new StagingArea(indexFile);
        if (Files.exists(indexFile)) {
            List<String> lines = Files.readAllLines(indexFile);
            for (String line : lines) {
                if (line.isBlank()) continue;
                int sep = line.lastIndexOf("::");
                if (sep == -1) continue;
                String path = line.substring(0, sep);
                String hash = line.substring(sep + 2);
                area.stagedFiles.put(path, hash);
            }
        }
        return area;
    }

    public void save() throws IOException {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> entry : stagedFiles.entrySet()) {
            lines.add(entry.getKey() + "::" + entry.getValue());
        }
        if (indexFile.getParent() != null) {
            Files.createDirectories(indexFile.getParent());
        }
        Files.write(indexFile, lines);
    }

    public void stageFile(String path, String hash) {
        stagedFiles.put(path, hash);
    }

    public void clear() {
        stagedFiles.clear();
    }

    public boolean isEmpty() {
        return stagedFiles.isEmpty();
    }

    public Map<String, String> getStagedFiles() {
        return stagedFiles;
    }
}
