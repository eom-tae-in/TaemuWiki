import java.nio.file.*;
import java.util.*;
import jdk.incubator.vector.*;

/**
 * 17-12 Vector API — 벡터 길이(species), 자동 벡터화가 되는 반복문과 안 되는 반복문(부동소수점 합, 조건부 합, 바이트 세기),
 * Vector API가 느려지는 경우(C1·인터프리터), AVX 폭에 따른 차이, 부동소수점 합의 결과 차이를 재요.
 *   javac --add-modules jdk.incubator.vector -d out VectorLab.java
 *   java --add-modules jdk.incubator.vector -Dstdout.encoding=UTF-8 -cp out VectorLab
 */
public class VectorLab {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "--add-modules", "jdk.incubator.vector", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static String result(List<String> out) { return out.stream().filter(l -> l.startsWith("RESULT")).findFirst().map(l -> l.substring(7)).orElse(String.join(" / ", out)); }
    static volatile double sink;

    static final VectorSpecies<Float> FS = FloatVector.SPECIES_PREFERRED;
    static final VectorSpecies<Integer> IS = IntVector.SPECIES_PREFERRED;
    static final VectorSpecies<Byte> BS = ByteVector.SPECIES_PREFERRED;
    static final int N = 1 << 16;                                      // 64K개 — 캐시 안에서 계산이 주인공이 되게
    static final float[] A = new float[N], B = new float[N], C = new float[N];
    static final int[] I = new int[N];
    static final byte[] BYTES = new byte[1 << 20];
    static {
        SplittableRandom r = new SplittableRandom(42);
        for (int i = 0; i < N; i++) { A[i] = (float) r.nextDouble(); B[i] = (float) r.nextDouble(); C[i] = (float) r.nextDouble(); I[i] = r.nextInt(1000); }
        for (int i = 0; i < BYTES.length; i++) BYTES[i] = (byte) r.nextInt(64);
    }

    // ---------- ② a*b+c ----------
    static void fmaScalar(float[] a, float[] b, float[] c) { for (int i = 0; i < a.length; i++) c[i] = a[i] * b[i] + c[i]; }
    static void fmaVector(float[] a, float[] b, float[] c) {
        int i = 0, up = FS.loopBound(a.length);
        for (; i < up; i += FS.length()) {
            FloatVector va = FloatVector.fromArray(FS, a, i), vb = FloatVector.fromArray(FS, b, i), vc = FloatVector.fromArray(FS, c, i);
            va.fma(vb, vc).intoArray(c, i);
        }
        for (; i < a.length; i++) c[i] = Math.fma(a[i], b[i], c[i]);   // 남은 꼬리
    }
    // ---------- ③ 부동소수점 합 ----------
    static float sumScalar(float[] a) { float s = 0; for (float v : a) s += v; return s; }
    static float sumVector(float[] a) {
        FloatVector acc = FloatVector.zero(FS);
        int i = 0, up = FS.loopBound(a.length);
        for (; i < up; i += FS.length()) acc = acc.add(FloatVector.fromArray(FS, a, i));
        float s = acc.reduceLanes(VectorOperators.ADD);
        for (; i < a.length; i++) s += a[i];
        return s;
    }
    // ---------- ④ 조건부 합 ----------
    static long condScalar(int[] a, int t) { long s = 0; for (int v : a) if (v > t) s += v; return s; }
    static long condVector(int[] a, int t) {
        IntVector acc = IntVector.zero(IS);
        int i = 0, up = IS.loopBound(a.length);
        for (; i < up; i += IS.length()) {
            IntVector v = IntVector.fromArray(IS, a, i);
            acc = acc.add(v, v.compare(VectorOperators.GT, t));             // 조건이 참인 칸만 더함(마스크)
        }
        long s = acc.reduceLanes(VectorOperators.ADD);
        for (; i < a.length; i++) if (a[i] > t) s += a[i];
        return s;
    }
    // ---------- ⑤ 바이트 세기 ----------
    static int countScalar(byte[] a, byte x) { int c = 0; for (byte v : a) if (v == x) c++; return c; }
    static int countVector(byte[] a, byte x) {
        int c = 0, i = 0, up = BS.loopBound(a.length);
        for (; i < up; i += BS.length()) c += ByteVector.fromArray(BS, a, i).compare(VectorOperators.EQ, x).trueCount();
        for (; i < a.length; i++) if (a[i] == x) c++;
        return c;
    }

    interface Op { double run(); }
    static double best(Op op, int warm, int reps) {
        double acc = 0;
        for (int i = 0; i < warm; i++) acc += op.run();
        long best = Long.MAX_VALUE;
        for (int r = 0; r < reps; r++) { long t = System.nanoTime(); acc += op.run(); best = Math.min(best, System.nanoTime() - t); }
        sink = acc;
        return best / 1e3;                                             // µs
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        System.out.println("① 이 CPU의 '선호' 벡터 길이(species) — 설정별");
        for (String[] f : new String[][] { {}, { "-XX:UseAVX=2" }, { "-XX:UseAVX=0" } }) {
            List<String> args = new ArrayList<>(List.of(f)); args.addAll(List.of("VectorLab", "species"));
            System.out.printf("   %-14s %s%n", f.length == 0 ? "기본(UseAVX=3)" : f[0], result(run(args.toArray(String[]::new))));
        }
        System.out.println("\n② c[i] = a[i]*b[i] + c[i], float 64K개 (µs, 데운 뒤 최소)");
        System.out.println("   " + result(run("VectorLab", "fma")));
        System.out.println("   -XX:-UseSuperWord(자동 벡터화 끔): " + result(run("-XX:-UseSuperWord", "VectorLab", "fma")));
        System.out.println("   -XX:UseAVX=2(256비트):             " + result(run("-XX:UseAVX=2", "VectorLab", "fma")));
        System.out.println("\n③ float 64K개의 합 (µs) — 자동 벡터화가 못 하는 일");
        System.out.println("   " + result(run("VectorLab", "sum")));
        System.out.println("\n④ int 64K개 중 t보다 큰 것만 더하기 (µs)");
        System.out.println("   " + result(run("VectorLab", "cond")));
        System.out.println("\n⑤ byte 1 MiB에서 한 값 세기 (µs)");
        System.out.println("   " + result(run("VectorLab", "count")));
        System.out.println("\n⑥ JIT(C2)이 아니면 — Vector API의 a*b+c (µs)");
        System.out.println("   C1만(-XX:TieredStopAtLevel=1): " + result(run("-XX:TieredStopAtLevel=1", "VectorLab", "fma")));
        System.out.println("   -Xint:                          " + result(run("-Xint", "VectorLab", "fmaSmall")));
    }

    static void child(String[] a) {
        switch (a[0]) {
            case "species" -> System.out.printf("RESULT float %d칸(%d비트) · int %d칸 · byte %d칸 · 최대 %d비트%n", FS.length(), FS.vectorBitSize(), IS.length(), BS.length(), VectorShape.preferredShape().vectorBitSize());
            case "fma" -> {
                float[] c1 = C.clone(), c2 = C.clone();
                double s = best(() -> { fmaScalar(A, B, c1); return c1[7]; }, 3000, 200);
                double v = best(() -> { fmaVector(A, B, c2); return c2[7]; }, 3000, 200);
                System.out.printf("RESULT 반복문(자동 벡터화) %.1f · Vector API %.1f%n", s, v);
            }
            case "fmaSmall" -> {
                float[] c2 = C.clone();
                double v = best(() -> { fmaVector(A, B, c2); return c2[7]; }, 1, 3);
                float[] c1 = C.clone();
                double s = best(() -> { fmaScalar(A, B, c1); return c1[7]; }, 1, 3);
                System.out.printf("RESULT 반복문 %.0f · Vector API %.0f%n", s, v);
            }
            case "sum" -> {
                double s = best(() -> sumScalar(A), 3000, 200), v = best(() -> sumVector(A), 3000, 200);
                double exact = 0; for (float x : A) exact += x;
                System.out.printf("RESULT 반복문 %.1f · Vector API %.1f · 결과: 반복문 %.6f, Vector API %.6f, double로 정확히 %.6f%n", s, v, sumScalar(A), sumVector(A), exact);
            }
            case "cond" -> {
                double s = best(() -> condScalar(I, 500), 3000, 200), v = best(() -> condVector(I, 500), 3000, 200);
                System.out.printf("RESULT 반복문 %.1f · Vector API %.1f · 결과 같음 %b%n", s, v, condScalar(I, 500) == condVector(I, 500));
            }
            case "count" -> {
                double s = best(() -> countScalar(BYTES, (byte) 7), 300, 50), v = best(() -> countVector(BYTES, (byte) 7), 300, 50);
                System.out.printf("RESULT 반복문 %.1f · Vector API %.1f · 결과 같음 %b%n", s, v, countScalar(BYTES, (byte) 7) == countVector(BYTES, (byte) 7));
            }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }
}
