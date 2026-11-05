import java.lang.management.ManagementFactory;
import java.util.*;
import javax.management.ObjectName;

/**
 * 같은 내용의 String이 아주 많을 때, GC가 내용 배열(byte[])을 하나로 합쳐 줄까?
 *   java -Xmx256m -cp out Dedup
 *   java -Xmx256m -XX:+UseStringDeduplication -cp out Dedup
 */
public class Dedup {
    public static void main(String[] args) throws Exception {
        List<String> keep = new ArrayList<>();
        for (int i = 0; i < 300_000; i++) {
            char[] chars = ("상태:" + "처리완료-".repeat(10) + (i % 10)).toCharArray();  // 내용은 10가지뿐
            keep.add(new String(chars));                                                // 객체는 30만 개
        }
        System.out.printf("만든 직후   byte[] %,d바이트%n", bytesOf("[B"));

        for (int round = 0; round < 6; round++) {          // 젊은 GC를 여러 번 일으켜 나이를 먹게 해요
            for (int j = 0; j < 400; j++) { byte[] junk = new byte[256 * 1024]; junk[0] = 1; }
            Thread.sleep(200);                              // 중복 제거 스레드가 일할 시간
        }
        System.out.printf("GC 여러 번 뒤 byte[] %,d바이트  (String %,d개는 그대로)%n", bytesOf("[B"), keep.size());
        System.out.println("서로 같은 객체? " + (keep.get(0) == keep.get(10)) + ", equals? " + keep.get(0).equals(keep.get(10)));
    }

    static long bytesOf(String cls) throws Exception {
        String out = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram", new Object[]{null}, new String[]{String[].class.getName()});
        for (String line : out.split("\n")) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 4 && f[3].equals(cls)) return Long.parseLong(f[2]);
        }
        return -1;
    }
}
