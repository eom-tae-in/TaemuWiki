import java.lang.management.CompilationMXBean;
import java.lang.management.ManagementFactory;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 27-15 ⑦ FutureLab ②와 같은 짧은 앱: 28의 AOT 코드(JEP 544)가 시작 때 JIT 시간을 얼마나 줄이나 */
public class AotApp {
    public static void main(String[] a) {
        long t0 = System.nanoTime();
        var list = IntStream.range(0, 50000).mapToObj(i -> "item" + i).collect(Collectors.toList());
        var m = list.stream().collect(Collectors.groupingBy(s -> s.length(), TreeMap::new, Collectors.counting()));
        long work = (System.nanoTime() - t0) / 1_000_000;
        CompilationMXBean c = ManagementFactory.getCompilationMXBean();
        System.out.println("일 " + work + "ms, JIT 컴파일 시간 누적 " + c.getTotalCompilationTime() + "ms, 결과 " + m);
    }
}
