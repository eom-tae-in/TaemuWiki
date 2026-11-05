import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) {                                   // 자식: 훅을 걸고 기다림
            Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("hook")));
            System.out.println("ready");
            Thread.sleep(60_000);
            return;
        }
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        StringBuilder sb = new StringBuilder();
        for (boolean force : new boolean[] { false, true }) {
            Process p = new ProcessBuilder(java, "Quiz.java", "child").redirectErrorStream(true).start();
            BufferedReader r = p.inputReader();
            String line;
            while ((line = r.readLine()) != null && !line.equals("ready")) { }
            if (force) p.toHandle().destroyForcibly(); else p.toHandle().destroy();     // SIGKILL / SIGTERM
            List<String> rest = new ArrayList<>();
            while ((line = r.readLine()) != null) if (!line.startsWith("Picked up")) rest.add(line);
            sb.append(rest).append(' ').append(p.waitFor()).append(" | ");
        }
        System.out.println(sb.toString().strip());
    }
}
