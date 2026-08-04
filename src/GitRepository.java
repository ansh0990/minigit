import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public class GitRepository {

    private static final String REPO_DIR_NAME = "repository";
    private static final Set<String> EXCLUDED_DIRS = new HashSet<>(Arrays.asList(
            REPO_DIR_NAME, ".git", ".idea", "out", "bin", "target"
    ));

    private final Path cwd;
    private final Path repoDir;
    private final Path objectsDir;
    private final Path commitsDir;
    private final Path stagingDir;
    private final Path stagingIndexFile;
    private final Path branchesDir;
    private final Path headFile;
    private final Path mergeHeadFile;

    public GitRepository() {
        this.cwd = Paths.get("").toAbsolutePath();
        this.repoDir = cwd.resolve(REPO_DIR_NAME);
        this.objectsDir = repoDir.resolve("objects");
        this.commitsDir = repoDir.resolve("commits");
        this.stagingDir = repoDir.resolve("staging");
        this.stagingIndexFile = stagingDir.resolve("index.txt");
        this.branchesDir = repoDir.resolve("branches");
        this.headFile = repoDir.resolve("HEAD");
        this.mergeHeadFile = repoDir.resolve("MERGE_HEAD");
    }

    public void init() throws IOException {
        if (Files.exists(repoDir)) {
            System.out.println("Repository already initialized.");
            return;
        }
        Files.createDirectories(objectsDir);
        Files.createDirectories(commitsDir);
        Files.createDirectories(stagingDir);
        Files.createDirectories(branchesDir);
        Files.write(headFile, Collections.singletonList("main"));
        Files.write(branchesDir.resolve("main"), Collections.singletonList(""));
        System.out.println("Initialized empty MiniGit repository.");
    }

    public void add(String filePathArg) throws IOException {
        requireRepo();
        Path file = cwd.resolve(filePathArg);
        if (!Files.exists(file) || Files.isDirectory(file)) {
            throw new RuntimeException("File not found: " + filePathArg);
        }
        byte[] content = FileUtil.read(file);
        String hash = HashUtil.sha1Hex(content);
        Path blobPath = objectsDir.resolve(hash);
        if (!Files.exists(blobPath)) {
            FileUtil.write(blobPath, content);
        }
        String relativePath = FileUtil.normalize(cwd.relativize(file).toString());
        StagingArea staging = StagingArea.load(stagingIndexFile);
        staging.stageFile(relativePath, hash);
        staging.save();
        System.out.println("Added: " + relativePath);
    }

    public void status() throws IOException {
        requireRepo();
        String currentBranch = getCurrentBranchName();
        String headCommitId = getBranchHead(currentBranch);

        Map<String, String> lastCommitFiles = headCommitId.isEmpty()
                ? new LinkedHashMap<>()
                : Commit.load(commitsDir, headCommitId).getFiles();

        StagingArea staging = StagingArea.load(stagingIndexFile);
        Map<String, String> stagedFiles = staging.getStagedFiles();

        List<String> workingFiles = FileUtil.listAllFiles(cwd, EXCLUDED_DIRS);

        Set<String> staged = new TreeSet<>(stagedFiles.keySet());
        Set<String> modified = new TreeSet<>();
        Set<String> untracked = new TreeSet<>();

        for (String path : workingFiles) {
            Path full = cwd.resolve(path);
            String currentHash;
            try {
                currentHash = HashUtil.sha1Hex(FileUtil.read(full));
            } catch (IOException e) {
                continue;
            }
            boolean inStaging = stagedFiles.containsKey(path);
            boolean inLastCommit = lastCommitFiles.containsKey(path);

            if (!inStaging && !inLastCommit) {
                untracked.add(path);
            } else if (inStaging) {
                if (!stagedFiles.get(path).equals(currentHash)) modified.add(path);
            } else {
                if (!lastCommitFiles.get(path).equals(currentHash)) modified.add(path);
            }
        }

        System.out.println("Staged Files");
        if (staged.isEmpty()) System.out.println("(none)"); else staged.forEach(System.out::println);
        System.out.println("\nModified Files");
        if (modified.isEmpty()) System.out.println("(none)"); else modified.forEach(System.out::println);
        System.out.println("\nUntracked Files");
        if (untracked.isEmpty()) System.out.println("(none)"); else untracked.forEach(System.out::println);
    }

    public void commit(String message) throws IOException {
        requireRepo();

        StagingArea staging = StagingArea.load(stagingIndexFile);
        if (staging.isEmpty()) {
            throw new RuntimeException("Nothing to commit. Use 'add' to stage files.");
        }

        String currentBranch = getCurrentBranchName();
        String parentId = getBranchHead(currentBranch);

        Map<String, String> snapshot = new LinkedHashMap<>();
        if (!parentId.isEmpty()) {
            snapshot.putAll(Commit.load(commitsDir, parentId).getFiles());
        }
        snapshot.putAll(staging.getStagedFiles());

        boolean isMergeResolution = Files.exists(mergeHeadFile);
        String mergeParentId = "";
        if (isMergeResolution) {
            List<String> mhLines = Files.readAllLines(mergeHeadFile);
            mergeParentId = mhLines.isEmpty() ? "" : mhLines.get(0).trim();
        }

        String hashSeed = message + System.nanoTime() + snapshot.toString();
        String commitId = HashUtil.shorten(HashUtil.sha1Hex(hashSeed));

        Commit newCommit = isMergeResolution
                ? new Commit(commitId, message, parentId, mergeParentId, snapshot)
                : new Commit(commitId, message, parentId, snapshot);
        newCommit.save(commitsDir);

        setBranchHead(currentBranch, commitId);

        staging.clear();
        staging.save();

        if (isMergeResolution) {
            Files.deleteIfExists(mergeHeadFile);
        }

        System.out.println("Commit ID:");
        System.out.println(commitId);
    }

    public void log() throws IOException {
        requireRepo();
        String currentBranch = getCurrentBranchName();
        String commitId = getBranchHead(currentBranch);
        if (commitId.isEmpty()) {
            System.out.println("No commits yet.");
            return;
        }
        while (commitId != null && !commitId.isEmpty()) {
            Commit c = Commit.load(commitsDir, commitId);
            System.out.println(c.toLogString());
            commitId = c.getParent();
        }
    }

    public void checkout(String target) throws IOException {
        requireRepo();
        Path branchFile = branchesDir.resolve(target);
        if (Files.exists(branchFile)) {
            String commitId = getBranchHead(target);
            if (!commitId.isEmpty()) restoreFilesFromCommit(commitId);
            Files.write(headFile, Collections.singletonList(target));
            System.out.println("Switched to branch '" + target + "'.");
            return;
        }
        if (Files.exists(commitsDir.resolve(target))) {
            restoreFilesFromCommit(target);
            Files.write(headFile, Collections.singletonList("DETACHED:" + target));
            System.out.println("Note: checking out '" + target + "'.");
            System.out.println("You are in detached HEAD state.");
            return;
        }
        throw new RuntimeException("No branch or commit found matching: " + target);
    }

    private void restoreFilesFromCommit(String commitId) throws IOException {
        Commit commit = Commit.load(commitsDir, commitId);
        for (Map.Entry<String, String> entry : commit.getFiles().entrySet()) {
            Path blob = objectsDir.resolve(entry.getValue());
            Path dest = cwd.resolve(entry.getKey());
            if (Files.exists(blob)) FileUtil.copyFile(blob, dest);
        }
    }

    public void branch(String name) throws IOException {
        requireRepo();
        Path newBranchFile = branchesDir.resolve(name);
        if (Files.exists(newBranchFile)) {
            throw new RuntimeException("Branch already exists: " + name);
        }
        String currentBranch = getCurrentBranchName();
        String headCommitId = getBranchHead(currentBranch);
        Files.write(newBranchFile, Collections.singletonList(headCommitId));
        System.out.println("Created branch: " + name);
    }

    public void listBranches() throws IOException {
        requireRepo();
        String currentBranch = getCurrentBranchName();
        List<Path> branchFiles;
        try (var stream = Files.list(branchesDir)) {
            branchFiles = stream.sorted().toList();
        }
        for (Path bf : branchFiles) {
            String name = bf.getFileName().toString();
            System.out.println((name.equals(currentBranch) ? "* " : "  ") + name);
        }
    }

    public void merge(String branchName) throws IOException {
        requireRepo();

        String currentBranch = getCurrentBranchName();
        if (currentBranch.startsWith("DETACHED:")) {
            throw new RuntimeException("Cannot merge while in detached HEAD state.");
        }
        if (currentBranch.equals(branchName)) {
            throw new RuntimeException("Cannot merge a branch into itself.");
        }
        if (!Files.exists(branchesDir.resolve(branchName))) {
            throw new RuntimeException("Branch not found: " + branchName);
        }

        String currentHead = getBranchHead(currentBranch);
        String targetHead = getBranchHead(branchName);

        if (targetHead.isEmpty()) {
            throw new RuntimeException("Branch has no commits: " + branchName);
        }

        if (currentHead.isEmpty()) {
            setBranchHead(currentBranch, targetHead);
            restoreFilesFromCommit(targetHead);
            System.out.println("Fast-forwarded '" + currentBranch + "' to " + targetHead);
            return;
        }

        String ancestorId = findCommonAncestor(currentHead, targetHead);

        if (ancestorId.equals(targetHead)) {
            System.out.println("Already up to date.");
            return;
        }

        if (ancestorId.equals(currentHead)) {
            setBranchHead(currentBranch, targetHead);
            restoreFilesFromCommit(targetHead);
            System.out.println("Fast-forward merge to " + targetHead);
            return;
        }

        Map<String, String> ancestorFiles = ancestorId.isEmpty()
                ? new LinkedHashMap<>()
                : Commit.load(commitsDir, ancestorId).getFiles();
        Map<String, String> currentFiles = Commit.load(commitsDir, currentHead).getFiles();
        Map<String, String> targetFiles = Commit.load(commitsDir, targetHead).getFiles();

        Map<String, String> mergedFiles = new LinkedHashMap<>();
        List<String> conflicts = new ArrayList<>();

        Set<String> allPaths = new TreeSet<>();
        allPaths.addAll(ancestorFiles.keySet());
        allPaths.addAll(currentFiles.keySet());
        allPaths.addAll(targetFiles.keySet());

        for (String path : allPaths) {
            String baseHash = ancestorFiles.get(path);
            String curHash = currentFiles.get(path);
            String tgtHash = targetFiles.get(path);

            boolean curChanged = !Objects.equals(baseHash, curHash);
            boolean tgtChanged = !Objects.equals(baseHash, tgtHash);

            if (!curChanged && !tgtChanged) {
                if (curHash != null) mergedFiles.put(path, curHash);
            } else if (curChanged && !tgtChanged) {
                if (curHash != null) mergedFiles.put(path, curHash);
            } else if (!curChanged && tgtChanged) {
                if (tgtHash != null) mergedFiles.put(path, tgtHash);
            } else {
                if (Objects.equals(curHash, tgtHash)) {
                    mergedFiles.put(path, curHash);
                } else {
                    conflicts.add(path);
                    String mergedHash = writeConflictFile(path, curHash, tgtHash, currentBranch, branchName);
                    mergedFiles.put(path, mergedHash);
                }
            }
        }

        for (Map.Entry<String, String> entry : mergedFiles.entrySet()) {
            Path blob = objectsDir.resolve(entry.getValue());
            Path dest = cwd.resolve(entry.getKey());
            if (Files.exists(blob)) FileUtil.copyFile(blob, dest);
        }

        if (!conflicts.isEmpty()) {
            StagingArea staging = StagingArea.load(stagingIndexFile);
            for (Map.Entry<String, String> entry : mergedFiles.entrySet()) {
                staging.stageFile(entry.getKey(), entry.getValue());
            }
            staging.save();

            Files.write(mergeHeadFile, Collections.singletonList(targetHead));

            System.out.println("Automatic merge failed; fix conflicts and commit the result.");
            System.out.println("Conflicting files:");
            conflicts.forEach(System.out::println);
            return;
        }

        String hashSeed = "Merge " + branchName + " into " + currentBranch + System.nanoTime() + mergedFiles.toString();
        String commitId = HashUtil.shorten(HashUtil.sha1Hex(hashSeed));

        Commit mergeCommit = new Commit(commitId,
                "Merge branch '" + branchName + "' into " + currentBranch,
                currentHead, targetHead, mergedFiles);
        mergeCommit.save(commitsDir);
        setBranchHead(currentBranch, commitId);

        System.out.println("Merge completed.");
        System.out.println("Commit ID:");
        System.out.println(commitId);
    }

    private String findCommonAncestor(String idA, String idB) throws IOException {
        Set<String> ancestorsOfA = new HashSet<>();
        String cur = idA;
        while (cur != null && !cur.isEmpty()) {
            ancestorsOfA.add(cur);
            cur = Commit.load(commitsDir, cur).getParent();
        }
        cur = idB;
        while (cur != null && !cur.isEmpty()) {
            if (ancestorsOfA.contains(cur)) return cur;
            cur = Commit.load(commitsDir, cur).getParent();
        }
        return "";
    }

    private String writeConflictFile(String path, String curHash, String tgtHash,
                                      String currentBranchName, String targetBranchName) throws IOException {
        byte[] curContent = (curHash != null && Files.exists(objectsDir.resolve(curHash)))
                ? FileUtil.read(objectsDir.resolve(curHash)) : new byte[0];
        byte[] tgtContent = (tgtHash != null && Files.exists(objectsDir.resolve(tgtHash)))
                ? FileUtil.read(objectsDir.resolve(tgtHash)) : new byte[0];

        StringBuilder sb = new StringBuilder();
        sb.append("<<<<<<< ").append(currentBranchName).append("\n");
        sb.append(new String(curContent, java.nio.charset.StandardCharsets.UTF_8));
        sb.append("\n=======\n");
        sb.append(new String(tgtContent, java.nio.charset.StandardCharsets.UTF_8));
        sb.append("\n>>>>>>> ").append(targetBranchName).append("\n");

        byte[] mergedBytes = sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String mergedHash = HashUtil.sha1Hex(mergedBytes);

        Path blobPath = objectsDir.resolve(mergedHash);
        if (!Files.exists(blobPath)) FileUtil.write(blobPath, mergedBytes);

        return mergedHash;
    }

    public void diff(String commitIdA, String commitIdB) throws IOException {
        requireRepo();
        Commit a = Commit.load(commitsDir, commitIdA);
        Commit b = Commit.load(commitsDir, commitIdB);

        Set<String> allPaths = new TreeSet<>();
        allPaths.addAll(a.getFiles().keySet());
        allPaths.addAll(b.getFiles().keySet());

        for (String path : allPaths) {
            String hashA = a.getFiles().get(path);
            String hashB = b.getFiles().get(path);
            if (hashA == null) {
                System.out.println("+ " + path + " (added in " + commitIdB + ")");
            } else if (hashB == null) {
                System.out.println("- " + path + " (removed in " + commitIdB + ")");
            } else if (!hashA.equals(hashB)) {
                System.out.println("~ " + path + " (modified)");
            }
        }
    }

    private void requireRepo() {
        if (!Files.exists(repoDir)) {
            throw new RuntimeException("Not a MiniGit repository. Run 'init' first.");
        }
    }

    private String getCurrentBranchName() throws IOException {
        List<String> lines = Files.readAllLines(headFile);
        return lines.isEmpty() ? "main" : lines.get(0).trim();
    }

    private String getBranchHead(String branch) throws IOException {
        if (branch.startsWith("DETACHED:")) return branch.substring("DETACHED:".length());
        Path branchFile = branchesDir.resolve(branch);
        if (!Files.exists(branchFile)) return "";
        List<String> lines = Files.readAllLines(branchFile);
        return lines.isEmpty() ? "" : lines.get(0).trim();
    }

    private void setBranchHead(String branch, String commitId) throws IOException {
        if (branch.startsWith("DETACHED:")) {
            Files.write(headFile, Collections.singletonList("DETACHED:" + commitId));
            return;
        }
        Files.write(branchesDir.resolve(branch), Collections.singletonList(commitId));
    }
}
