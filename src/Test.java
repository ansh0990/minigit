public class Test {
    public static void main(String[] args) throws Exception {
        GitRepository repo = new GitRepository();

        repo.add("notes.txt");
        repo.commit("First commit");
        repo.log();
    }
}
