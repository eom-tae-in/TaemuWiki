import java.util.*;
/** 04-02 🏭 — Map<Long, Long> 항목 100만 개의 진짜 크기: 실행 후 다른 터미널에서 jcmd <pid> GC.class_histogram */
public class MapCost {
    public static void main(String[] a) throws Exception {
        Map<Long, Long> m = new HashMap<>();
        for (long i = 0; i < 1_000_000; i++) m.put(i + 1000, i * 3 + 1_000_000);
        System.out.println("ready"); Thread.sleep(8000); System.out.println(m.size());
    }
}
