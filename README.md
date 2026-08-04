# MiniGit — A Simplified Version Control System in Java

MiniGit is a from-scratch, simplified reimplementation of core Git concepts:
content-addressable blob storage, SHA-1 hashing, a staging area, commit
snapshots with parent pointers, branches, checkout, and a real three-way
merge with conflict detection.

## Project Structure
At runtime, MiniGit creates a `repository/` folder in whatever directory
you run it from:
## Build

Requires JDK 11+.

```bash
cd src
javac -d ../out *.java
```

## Run

```bash
cd out

java Main init
java Main add notes.txt
java Main status
java Main commit "First Commit"
java Main log
java Main branch feature-login
java Main branch                 # lists branches, marks current with *
java Main checkout feature-login
java Main merge main             # three-way merge with conflict detection
```

## Commands

| Command | Description |
|---|---|
| `init` | Creates `repository/` with `objects/`, `commits/`, `staging/`, `branches/`, and a `HEAD` pointing at `main`. |
| `add <file>` | Hashes the file's content (SHA-1), stores it as a blob in `objects/`, and records `path -> hash` in the staging index. |
| `status` | Lists **Staged Files**, **Modified Files**, and **Untracked Files**. |
| `commit "<message>"` | Builds a full-tree snapshot, hashes it into a 10-character commit id, writes `commits/<id>/metadata.txt`, moves the current branch pointer, and clears staging. If a merge conflict was just resolved, this commit records **two parents** instead of one. |
| `log` | Walks the current branch's commit chain via parent pointers, newest first. Merge commits show a `Merge: <parent1> + <parent2>` line. |
| `checkout <branch>` | Restores all files from that branch's head commit and switches `HEAD` to it. |
| `checkout <commitId>` | Restores files from that exact commit and enters **detached HEAD** state. |
| `branch <name>` | Creates a new branch pointing at the current branch's head commit. |
| `branch` (no args) | Lists all branches, marking the current one with `*`. |
| `merge <branch>` | Three-way merge: fast-forwards when possible, auto-merges non-conflicting changes, and writes Git-style `<<<<<<<`/`=======`/`>>>>>>>` conflict markers when both branches changed the same file. Conflicts must be resolved and committed manually — that commit then correctly records both branches as parents via a `MERGE_HEAD` pointer. |
| `diff <idA> <idB>` | Compares two commits' file snapshots and reports added/removed/modified paths. |

## How Merge Works

1. **Find the common ancestor** by walking both branches' parent chains
   until a shared commit is found.
2. **Compare three versions of every file** — the ancestor's, the current
   branch's, and the target branch's.
3. If only one side changed a file, take that side's version. If both
   changed it identically, keep it. If both changed it *differently*,
   write conflict markers and stop for manual resolution.
4. If conflicts occur, a `MERGE_HEAD` file remembers the other branch's
   commit id. The next `commit` sees this file, builds a two-parent
   commit, and deletes `MERGE_HEAD` — mirroring how real Git tracks an
   in-progress merge.

## Design Notes / Simplifications

- Commits store a **full snapshot** rather than git-style tree deltas —
  simpler to reason about, while still deduplicating identical file
  content at the blob level.
- `status`'s "modified" detection is content-hash based, not a byte-level
  diff.
- `diff` is file-level only (added/removed/modified), not line-level.

## Roadmap / Ways to Extend

- Line-level `diff`.
- `.minigitignore` support.
- Compress blobs/commits with `java.util.zip`.
- `tag` command for named pointers to specific commits.
- A JavaFX GUI on top of `GitRepository`.

## Talking Points for Interviews

- Content-addressable storage: identical file content is only ever stored
  once (`objects/<sha1>`), mirroring how Git deduplicates blobs.
- Commits form a linked list via parent pointers; merge commits have
  **two** parents, forming a proper DAG instead of a straight line.
- Branches are just named pointers to a commit id — cheap to create.
- `MERGE_HEAD` demonstrates tracking multi-step operation state across
  separate command invocations, the same pattern real Git uses.
