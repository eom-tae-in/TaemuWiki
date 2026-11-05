import java.nio.file.*;
import java.util.*;

/** 16-10 퀴즈 2 — 출력을 예측해 보세요. (JDK 25, CPU 2개 이상·메모리 2 GB 이상인 기계에서 GC 옵션 조합을 줬을 때 JVM의 반응) */
public class Quiz {
    public static void main(String[] args) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String[][] cases = {
            { "-XX:+UseZGC", "-XX:+UseG1GC" },
            { "-XX:-UseG1GC" },
            { "-XX:+UseEpsilonGC" },
            { "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational" },
        };
        for (String[] c : cases) {
            List<String> cmd = new ArrayList<>(List.of(java)); cmd.addAll(List.of(c)); cmd.addAll(List.of("-Xlog:gc", "-version"));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            List<String> out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).toList();
            int code = p.waitFor();
            String first = out.stream().filter(l -> l.contains("Using ") || l.contains("selected") || l.contains("experimental")).findFirst().orElse("?");
            System.out.println((code == 0 ? "OK  " : "ERR ") + first.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", "").replace("Error: ", ""));
        }
    }
}
