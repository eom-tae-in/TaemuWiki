import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 01-08 실습 1 — Hello World 프로세스 안에는 스레드가 몇 개 있을까?
 * 실행: java JvmThreads.java
 */
public class JvmThreads {
    public static void main(String[] args) throws Exception {
        ProcessHandle me = ProcessHandle.current();
        System.out.println("이 프로세스의 번호(PID): " + me.pid());
        System.out.println("CPU 코어(이 JVM이 쓸 수 있는 수): " + Runtime.getRuntime().availableProcessors());

        // ① 자바 코드에서 보이는 스레드
        var threads = Thread.getAllStackTraces().keySet();
        System.out.println("\n① 자바에서 보이는 스레드: " + threads.size() + "개");
        threads.stream()
               .sorted((a, b) -> a.getName().compareTo(b.getName()))
               .forEach(t -> System.out.printf("   %-28s 데몬=%-5b 상태=%s%n", t.getName(), t.isDaemon(), t.getState()));

        // ② 운영체제가 보는 스레드 수 (리눅스만: /proc/self/status의 Threads 줄)
        Path status = Path.of("/proc/self/status");
        if (Files.exists(status)) {
            Files.readAllLines(status).stream()
                 .filter(l -> l.startsWith("Threads:"))
                 .forEach(l -> System.out.println("\n② 운영체제가 보는 스레드 수 → " + l.replace("Threads:", "").trim() + "개"));
            // 운영체제에 등록된 스레드 이름 (앞 15글자까지만 보여요)
            try (var tasks = Files.list(Path.of("/proc/self/task"))) {
                var names = tasks.map(d -> {
                    try { return Files.readString(d.resolve("comm")).trim(); } catch (Exception e) { return "?"; }
                }).sorted().toList();
                System.out.println("   " + String.join(", ", names));
            }
        } else {
            System.out.println("\n② (리눅스가 아니면) 다른 터미널에서 확인: macOS → ps -M " + me.pid() + " | wc -l");
        }
        System.out.println("   차이는 GC·JIT 컴파일러처럼 자바 코드에 보이지 않는 JVM 내부 스레드예요.");
    }
}
