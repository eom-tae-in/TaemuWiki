import java.lang.ref.WeakReference;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;
import java.util.Random;

/**
 * 27-15 값 객체(JEP 401, JDK 28 미리보기)를 진짜로 돌려 보기.
 * 실행: java --enable-preview --source 28 -Xmx1g ValueLab.java   (JDK 28 조기 접근 빌드 필요)
 */
public class ValueLab {
    record IdPoint(int x, int y) { }              // 지금까지의 레코드: 정체성 있음
    value record ValPoint(int x, int y) { }       // 값 레코드: 정체성 없음
    record IdPixel(short x, short y) { }
    value record ValPixel(short x, short y) { }   // 4바이트짜리 값
    value record Fraction(int num, int den) {     // 필드는 달라도 같은 값일 수 있는 예
        @Override public boolean equals(Object o) { return o instanceof Fraction f && (long) num * f.den == (long) f.num * den; }
        @Override public int hashCode() { return Double.hashCode((double) num / den); }
    }

    static long used() {
        for (int i = 0; i < 4; i++) System.gc();
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }

    public static void main(String[] args) {
        System.out.println("⑥-1 정체성이 사라지면 (JDK " + Runtime.version() + ", --enable-preview)");
        System.out.println("  new IdPoint(1,2) == new IdPoint(1,2)   → " + (new IdPoint(1, 2) == new IdPoint(1, 2)));
        System.out.println("  new ValPoint(1,2) == new ValPoint(1,2) → " + (new ValPoint(1, 2) == new ValPoint(1, 2)));
        Integer c = 128, d = 128;
        System.out.println("  Integer 128 == 128                     → " + (c == d));
        System.out.println("  LocalDate.of(2027,3,1) 두 개 ==        → " + (LocalDate.of(2027, 3, 1) == LocalDate.of(2027, 3, 1)));
        Fraction half = new Fraction(1, 2), twoQuarters = new Fraction(2, 4);
        System.out.println("  분수 1/2와 2/4: == " + (half == twoQuarters) + ", equals " + half.equals(twoQuarters));
        System.out.println("  Objects.hasIdentity: IdPoint " + Objects.hasIdentity(new IdPoint(1, 2)) + ", ValPoint " + Objects.hasIdentity(new ValPoint(1, 2)));
        try { Object o = new ValPoint(1, 2); synchronized (o) { System.out.println("  잠금 성공?"); } }
        catch (RuntimeException e) { System.out.println("  synchronized(값 객체) → " + e); }
        try { new WeakReference<Object>(new ValPoint(1, 2)); System.out.println("  WeakReference 성공?"); }
        catch (RuntimeException e) { System.out.println("  new WeakReference(값 객체) → " + e); }

        System.out.println("⑥-2 " + N + "개를 배열에 담고 섞은 뒤 모두 더하기 (메모리 | 가장 빠른 회)");
        idPixels();
        valPixels();
        integers();
        idPoints();
        valPoints();
    }

    static final int N = 2_000_000;

    // 타입마다 메서드를 따로 둔 까닭: 제네릭 하나로 묶으면 평평한 배열에서 꺼낼 때마다 객체로 다시 싸게 돼 비교가 틀어져요
    static void idPixels() {
        long before = used();
        IdPixel[] arr = new IdPixel[N];
        for (int i = 0; i < N; i++) arr[i] = new IdPixel((short) i, (short) 1);
        double mb = (used() - before) / 1048576.0;
        Collections.shuffle(Arrays.asList(arr), new Random(1));
        long best = Long.MAX_VALUE, s = 0;
        for (int r = 0; r < 40; r++) {
            long t = System.nanoTime();
            for (IdPixel p : arr) s += p.x() + p.y();
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("  record IdPixel(short, short)        %5.1fMB | %5.2fms (%d)%n", mb, best / 1e6, s % 10);
    }

    static void valPixels() {
        long before = used();
        ValPixel[] arr = new ValPixel[N];
        for (int i = 0; i < N; i++) arr[i] = new ValPixel((short) i, (short) 1);
        double mb = (used() - before) / 1048576.0;
        Collections.shuffle(Arrays.asList(arr), new Random(1));
        long best = Long.MAX_VALUE, s = 0;
        for (int r = 0; r < 40; r++) {
            long t = System.nanoTime();
            for (ValPixel p : arr) s += p.x() + p.y();
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("  value record ValPixel(short, short) %5.1fMB | %5.2fms (%d)%n", mb, best / 1e6, s % 10);
    }

    static void integers() {
        long before = used();
        Integer[] arr = new Integer[N];
        for (int i = 0; i < N; i++) arr[i] = i;
        double mb = (used() - before) / 1048576.0;
        Collections.shuffle(Arrays.asList(arr), new Random(1));
        long best = Long.MAX_VALUE, s = 0;
        for (int r = 0; r < 40; r++) {
            long t = System.nanoTime();
            for (Integer p : arr) s += p;
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("  Integer                             %5.1fMB | %5.2fms (%d)%n", mb, best / 1e6, s % 10);
    }

    static void idPoints() {
        long before = used();
        IdPoint[] arr = new IdPoint[N];
        for (int i = 0; i < N; i++) arr[i] = new IdPoint(i, 1);
        double mb = (used() - before) / 1048576.0;
        Collections.shuffle(Arrays.asList(arr), new Random(1));
        long best = Long.MAX_VALUE, s = 0;
        for (int r = 0; r < 40; r++) {
            long t = System.nanoTime();
            for (IdPoint p : arr) s += p.x() + p.y();
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("  record IdPoint(int, int)            %5.1fMB | %5.2fms (%d)%n", mb, best / 1e6, s % 10);
    }

    static void valPoints() {
        long before = used();
        ValPoint[] arr = new ValPoint[N];
        for (int i = 0; i < N; i++) arr[i] = new ValPoint(i, 1);
        double mb = (used() - before) / 1048576.0;
        Collections.shuffle(Arrays.asList(arr), new Random(1));
        long best = Long.MAX_VALUE, s = 0;
        for (int r = 0; r < 40; r++) {
            long t = System.nanoTime();
            for (ValPoint p : arr) s += p.x() + p.y();
            best = Math.min(best, System.nanoTime() - t);
        }
        System.out.printf("  value record ValPoint(int, int)     %5.1fMB | %5.2fms (%d)%n", mb, best / 1e6, s % 10);
    }
}
