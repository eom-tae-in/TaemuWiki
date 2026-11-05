import java.lang.management.ManagementFactory;
import java.util.*;
import javax.management.ObjectName;

/** 박싱의 비용: 시간과 메모리 */
public class BoxCost {
    static long boxedSum(int n) { Long sum = 0L; for (int i = 0; i < n; i++) sum += i; return sum; }
    static long primSum(int n)  { long sum = 0;  for (int i = 0; i < n; i++) sum += i; return sum; }

    public static void main(String[] args) throws Exception {
        for (int round = 1; round <= 3; round++) {
            long t0 = System.nanoTime(); long a = boxedSum(50_000_000); long t1 = System.nanoTime();
            long b = primSum(50_000_000); long t2 = System.nanoTime();
            System.out.printf("%d회차  Long sum: %4d ms   long sum: %3d ms   (%b)%n", round, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, a == b);
        }

        long before = heapOf("java.lang.Integer") ;
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < 1_000_000; i++) list.add(i + 1000);       // 캐시 밖의 값
        long after = heapOf("java.lang.Integer");
        int[] arr = new int[1_000_000];
        System.out.printf("List<Integer> 100만 개: Integer 객체 %,d바이트 + 참조 배열 약 %,d바이트%n", after - before, 4L * list.size());
        System.out.printf("int[] 100만 개      : %,d바이트%n", 16L + 4L * arr.length);
    }

    static long heapOf(String cls) throws Exception {
        String out = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                new Object[]{null}, new String[]{String[].class.getName()});
        for (String line : out.split("\n")) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 4 && f[3].equals(cls)) return Long.parseLong(f[2]);
        }
        return 0;
    }
}
