import java.nio.file.*;

public class Quiz {
    static boolean myPerfFile() {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"), "hsperfdata_" + System.getProperty("user.name"));
        return Files.exists(dir.resolve(String.valueOf(ProcessHandle.current().pid())));   // jps·jstat이 읽는 파일
    }
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { System.out.println("child " + myPerfFile()); return; }
        System.out.println("parent " + myPerfFile());
        String java = ProcessHandle.current().info().command().orElseThrow();
        new ProcessBuilder(java, "-XX:-UsePerfData", "-cp", System.getProperty("java.class.path"), "Quiz", "child")
                .redirectOutput(ProcessBuilder.Redirect.INHERIT).start().waitFor();
    }
}
