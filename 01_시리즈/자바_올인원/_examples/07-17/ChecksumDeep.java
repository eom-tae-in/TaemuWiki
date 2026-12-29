import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** CRC32를 직접 만들어 보고, 빠르기와 한계를 재기 (🔎 내부 동작) */
public class ChecksumDeep {
    /** 바이트 하나(0~255)를 넣었을 때 레지스터가 어떻게 바뀌는지 미리 계산한 표 */
    static final int[] TABLE = new int[256];
    static {
        for (int i = 0; i < 256; i++) {
            int c = i;
            for (int k = 0; k < 8; k++) c = (c & 1) != 0 ? (c >>> 1) ^ 0xEDB88320 : c >>> 1;
            TABLE[i] = c;
        }
    }

    static int myCrc(byte[] data) {
        int c = 0xFFFFFFFF;                                     // 모두 1로 시작
        for (byte b : data) c = (c >>> 8) ^ TABLE[(c ^ b) & 0xFF];
        return ~c;                                              // 마지막에 뒤집기
    }

    static int jdkCrc(byte[] data) { return (int) value(new CRC32(), data); }

    static long value(Checksum sum, byte[] data) { sum.update(data, 0, data.length); return sum.getValue(); }

    static String hex(int v) { return HexFormat.of().toHexDigits(v); }

    static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    public static void main(String[] args) throws Exception {
        byte[] hello = utf8("hello");
        System.out.println("① 직접 만든 표 방식 " + hex(myCrc(hello)) + " · JDK CRC32 " + hex(jdkCrc(hello))
                + " · CRC32C " + hex((int) value(new CRC32C(), hello)) + " · Adler32 " + hex((int) value(new Adler32(), hello)));

        byte[] original = utf8("송금: 10000원");
        byte[] forged = forge(utf8("송금: 99999원 "), jdkCrc(original));
        System.out.println("② 원본 CRC " + hex(jdkCrc(original)) + " · 금액을 고치고 4바이트를 붙인 것 CRC " + hex(jdkCrc(forged)));
        System.out.println("   SHA-256 앞부분 " + sha(original) + " / " + sha(forged));

        Random r = new Random(7);
        Set<Integer> seen = new HashSet<>();
        byte[] b = new byte[8];
        int n = 0;
        do { r.nextBytes(b); n++; } while (seen.add(jdkCrc(b)));
        System.out.printf("③ 아무 8바이트나 만들 때, 다른 데이터인데 CRC가 처음 같아진 건 %,d개째%n", n);

        byte[] big = new byte[64 << 20];                        // 64 MiB
        r.nextBytes(big);
        System.out.println("④ 64 MiB 계산 시간(다섯 번 중 가장 빠른 것)");
        time("CRC32", () -> value(new CRC32(), big));
        time("CRC32C", () -> value(new CRC32C(), big));
        time("Adler32", () -> value(new Adler32(), big));
        time("직접 만든 CRC32", () -> myCrc(big));
        time("MD5", () -> MessageDigest.getInstance("MD5").digest(big));
        time("SHA-256", () -> MessageDigest.getInstance("SHA-256").digest(big));
    }

    interface Job { Object run() throws Exception; }

    static void time(String name, Job job) throws Exception {
        long best = Long.MAX_VALUE;
        Object keep = null;
        for (int i = 0; i < 5; i++) {
            long t = System.nanoTime();
            keep = job.run();
            best = Math.min(best, System.nanoTime() - t);
        }
        if (keep == null) throw new AssertionError();
        System.out.printf("   %-14s %6.1f ms%n", name, best / 1e6);
    }

    /** head 뒤에 붙이면 전체 CRC가 target이 되는 4바이트를 구해 붙인다. 표를 거꾸로 따라간다. */
    static byte[] forge(byte[] head, int target) {
        int want = ~target, have = ~jdkCrc(head);
        int[] idx = new int[4];
        for (int i = 3; i >= 0; i--) {                          // 뒤에서부터: 결과의 맨 위 바이트가 표의 어느 칸에서 왔나
            for (int t = 0; t < 256; t++) if (TABLE[t] >>> 24 == want >>> 24) { idx[i] = t; break; }
            want = (want ^ TABLE[idx[i]]) << 8;
        }
        byte[] out = Arrays.copyOf(head, head.length + 4);
        for (int i = 0; i < 4; i++) {                           // 앞에서부터: 그 칸이 뽑히게 만드는 바이트
            out[head.length + i] = (byte) (have ^ idx[i]);
            have = (have >>> 8) ^ TABLE[idx[i]];
        }
        return out;
    }

    static String sha(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).substring(0, 8);
    }
}
