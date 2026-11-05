import java.nio.file.*;
import java.time.Duration;
import jdk.jfr.*;
import jdk.jfr.consumer.*;

public class Quiz {
    @Name("quiz.Step") static class Step extends Event { int n; }

    public static void main(String[] args) throws Exception {
        Path f = Files.createTempFile("quiz", ".jfr");
        try (Recording r = new Recording()) {
            r.enable(Step.class).withThreshold(Duration.ofMillis(10));
            r.start();
            for (int i = 0; i < 6; i++) {
                Step s = new Step();
                s.begin();
                s.n = i;
                if (i % 3 == 0) Thread.sleep(20);
                s.commit();
            }
            Step noBegin = new Step();
            noBegin.n = 99;
            noBegin.commit();
            r.stop();
            r.dump(f);
        }
        System.out.println(RecordingFile.readAllEvents(f).stream().filter(e -> e.getEventType().getName().equals("quiz.Step")).map(e -> e.getInt("n")).toList());
        System.out.println(new Step().isEnabled());
        Files.delete(f);
    }
}
