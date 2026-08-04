public class CommandParser {

    private final GitRepository repo = new GitRepository();

    public void execute(String[] args) {
        if (args.length == 0) {
            printUsage();
            return;
        }
        String command = args[0];
        try {
            switch (command) {
                case "init": repo.init(); break;
                case "add": requireArg(args, 1, "Usage: java Main add <file>"); repo.add(args[1]); break;
                case "status": repo.status(); break;
                case "commit": requireArg(args, 1, "Usage: java Main commit \"<message>\""); repo.commit(args[1]); break;
                case "log": repo.log(); break;
                case "checkout": requireArg(args, 1, "Usage: java Main checkout <commitId|branch>"); repo.checkout(args[1]); break;
                case "merge":
                    requireArg(args, 1, "Usage: java Main merge <branch>");
                    repo.merge(args[1]);
                    break;
                case "branch":
                    if (args.length < 2) repo.listBranches();
                    else repo.branch(args[1]);
                    break;
                default:
                    System.out.println("Unknown command: " + command);
                    printUsage();
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private void requireArg(String[] args, int index, String usageMessage) {
        if (args.length <= index) throw new RuntimeException(usageMessage);
    }

    private void printUsage() {
        System.out.println("MiniGit - a simplified version control system");
        System.out.println("Usage:");
        System.out.println("  java Main init");
        System.out.println("  java Main add <file>");
        System.out.println("  java Main status");
        System.out.println("  java Main commit \"<message>\"");
        System.out.println("  java Main log");
        System.out.println("  java Main checkout <commitId|branch>");
        System.out.println("  java Main branch [name]");
    }
}
