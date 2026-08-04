import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Commit {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss");

    private final String id;
    private final String message;
    private final String timestamp;
    private final String parent;
    private final String mergeParent;
    private final Map<String, String> files;

    public Commit(String id, String message, String parent, Map<String, String> files) {
        this(id, message, parent, "", files);
    }

    public Commit(String id, String message, String parent, String mergeParent, Map<String, String> files) {
        this.id = id;
        this.message = message;
        this.parent = parent == null ? "" : parent;
        this.mergeParent = mergeParent == null ? "" : mergeParent;
        this.files = files;
        this.timestamp = LocalDateTime.now().format(FORMATTER);
    }

    private Commit(String id, String message, String timestamp, String parent, String mergeParent, Map<String, String> files) {
        this.id = id;
        this.message = message;
        this.timestamp = timestamp;
        this.parent = parent;
        this.mergeParent = mergeParent;
        this.files = files;
    }

    public String getId() { return id; }
    public String getMessage() { return message; }
    public String getTimestamp() { return timestamp; }
    public String getParent() { return parent; }
    public String getMergeParent() { return mergeParent; }
    public boolean isMergeCommit() { return mergeParent != null && !mergeParent.isEmpty(); }
    public Map<String, String> getFiles() { return files; }

    public void save(Path commitsDir) throws IOException {
        Path commitDir = commitsDir.resolve(id);
        Files.createDirectories(commitDir);

        List<String> lines = new ArrayList<>();
        lines.add("id=" + id);
        lines.add("message=" + message);
        lines.add("timestamp=" + timestamp);
        lines.add("parent=" + parent);
        lines.add("mergeParent=" + mergeParent);
        lines.add("files:");
        for (Map.Entry<String, String> entry : files.entrySet()) {
            lines.add(entry.getKey() + "::" + entry.getValue());
        }

        Files.write(commitDir.resolve("metadata.txt"), lines);
    }

    public static Commit load(Path commitsDir, String id) throws IOException {
        Path metaFile = commitsDir.resolve(id).resolve("metadata.txt");
        if (!Files.exists(metaFile)) {
            throw new IOException("Commit not found: " + id);
        }

        List<String> lines = Files.readAllLines(metaFile);
        String loadedId = id;
        String message = "";
        String timestamp = "";
        String parent = "";
        String mergeParent = "";
        Map<String, String> files = new LinkedHashMap<>();

        boolean inFiles = false;
        for (String line : lines) {
            if (line.equals("files:")) { inFiles = true; continue; }
            if (!inFiles) {
                int eq = line.indexOf('=');
                if (eq == -1) continue;
                String key = line.substring(0, eq);
                String value = line.substring(eq + 1);
                switch (key) {
                    case "id": loadedId = value; break;
                    case "message": message = value; break;
                    case "timestamp": timestamp = value; break;
                    case "parent": parent = value; break;
                    case "mergeParent": mergeParent = value; break;
                }
            } else {
                if (line.isBlank()) continue;
                int sep = line.lastIndexOf("::");
                if (sep == -1) continue;
                files.put(line.substring(0, sep), line.substring(sep + 2));
            }
        }

        return new Commit(loadedId, message, timestamp, parent, mergeParent, files);
    }

    public String toLogString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Commit: ").append(id).append("\n");
        sb.append("Message: ").append(message).append("\n");
        sb.append("Date: ").append(timestamp).append("\n");
        if (isMergeCommit()) {
            sb.append("Merge: ").append(parent).append(" + ").append(mergeParent).append("\n");
        }
        sb.append("---------------------");
        return sb.toString();
    }
}
