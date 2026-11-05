/** 16-06 퀴즈 2 — 출력을 예측해 보세요. (JDK 25 HotSpot의 규칙을 그대로 옮긴 계산) */
public class Quiz {
    static String defaultGc(int cpus, int memMiB) {                  // 서버급 기계 = CPU 2개 이상 + 메모리 2 GB - 256 MB 이상
        return cpus >= 2 && memMiB >= 2048 - 256 ? "G1" : "Serial";
    }
    static int parallelGcThreads(int cpus) {                         // 8개까지는 CPU 수, 그 위로는 5/8씩
        return cpus <= 8 ? cpus : 8 + (cpus - 8) * 5 / 8;
    }
    static int g1ConcThreads(int parallel) { return Math.max((parallel + 2) / 4, 1); }

    public static void main(String[] args) {
        int[][] machines = { { 1, 8192 }, { 4, 1024 }, { 4, 4096 }, { 12, 16384 }, { 40, 65536 } };
        for (int[] m : machines) {
            String gc = defaultGc(m[0], m[1]);
            int p = parallelGcThreads(m[0]);
            System.out.println(m[0] + "CPU/" + m[1] + "MiB → " + gc + (gc.equals("G1") ? " " + p + "+" + g1ConcThreads(p) : ""));
        }
    }
}
