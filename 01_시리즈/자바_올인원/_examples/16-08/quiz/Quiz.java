/** 16-08 퀴즈 2 — 출력을 예측해 보세요. (JDK 25 G1의 리전 크기 규칙과 Humongous 규칙을 그대로 옮긴 계산) */
public class Quiz {
    static final long MiB = 1L << 20;

    static long regionSize(long maxHeap) {                            // 힙 ÷ 2048을 1~32 MiB로 자른 뒤 2의 거듭제곱으로 올림
        long r = Math.max(MiB, Math.min(32 * MiB, maxHeap / 2048));
        return Long.highestOneBit(r) == r ? r : Long.highestOneBit(r) << 1;
    }
    static String place(int arrayLength, long region) {               // byte[] = 헤더 16바이트 + 길이
        long bytes = 16 + arrayLength;
        if (bytes <= region / 2) return "Eden";                        // 리전 절반 이하는 보통 객체
        return "H" + (bytes + region - 1) / region;                   // 절반을 넘으면 Humongous, 리전 몇 개?
    }

    public static void main(String[] args) {
        for (long heapMiB : new long[] { 3072, 24576, 102400 }) System.out.print(heapMiB + "→" + regionSize(heapMiB * MiB) / MiB + " ");
        System.out.println();
        long r = regionSize(3072 * MiB);
        for (int len : new int[] { 1_000_000, 1_100_000, 2_097_152, 4_194_304 }) System.out.print(len + ":" + place(len, r) + " ");
        System.out.println();
    }
}
