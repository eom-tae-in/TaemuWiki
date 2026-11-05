import java.nio.file.*;
import java.time.Duration;
import jdk.jfr.Recording;
import jdk.jfr.consumer.*;

public class Quiz {
    static int work(int x) { return x * 3 + 1; }

    public static void main(String[] args) throws Exception {
        try (Recording r = new Recording()) {
            r.enable("jdk.Compilation").withThreshold(Duration.ZERO);
            r.enable("jdk.CompilerInlining");
            r.start();
            long s = 0;
            for (int i = 0; i < 20_000_000; i++) s += work(i);
            Thread.sleep(500);                               // 진행 중인 컴파일이 끝나길 기다림
            r.stop();
            Path f = Files.createTempFile("quiz", ".jfr");
            r.dump(f);
            boolean compiled = false, inlined = false;
            for (RecordedEvent e : RecordingFile.readAllEvents(f)) {
                if (e.getEventType().getName().equals("jdk.Compilation") && e.getString("method.name").equals("work")) compiled = true;
                if (e.getEventType().getName().equals("jdk.CompilerInlining") && e.getString("callee.name").equals("work") && e.getBoolean("succeeded")) inlined = true;
            }
            Files.delete(f);
            System.out.println("compiled=" + compiled + " inlined=" + inlined + (s == 42 ? "!" : ""));
        }
    }
}
