import java.util.*;

/** JNI로 C 함수를 부르는 쪽. 라이브러리 libdemo.so는 demo.c를 gcc로 빌드한 것. */
public class Native {
    static { System.loadLibrary("demo"); }                 // libdemo.so를 java.library.path에서 찾아 올림

    static native int add(int a, int b);
    static native long sumCopy(int[] arr);                 // GetIntArrayElements — 복사본일 수 있음
    static native boolean elementsAreCopy(int[] arr);
    static native long sumCritical(int[] arr);             // GetPrimitiveArrayCritical — 보통 복사 없음
    static native String greet(String name);
    static native void callBack(Runnable r);
    static native void throwIt();
    static native int crash();

    static int addJava(int a, int b) { return a + b; }
    static long sumJava(int[] arr) { long s = 0; for (int v : arr) s += v; return s; }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "basic" -> {
                System.out.println("add(2, 3) = " + add(2, 3));
                int[] arr = { 1, 2, 3, 4, 5 };
                System.out.println("sumCopy = " + sumCopy(arr) + " · sumCritical = " + sumCritical(arr) + " · GetIntArrayElements가 복사본? " + elementsAreCopy(arr));
                System.out.println(greet("자바"));
                callBack(() -> System.out.println("C가 다시 부른 자바 람다 — 스택: " + StackWalker.getInstance().walk(s -> s.map(f -> f.getMethodName() + (f.isNativeMethod() ? "(Native)" : "")).limit(4).toList())));
                try { throwIt(); } catch (IllegalStateException e) { System.out.println("잡은 예외: " + e.getMessage() + " · 맨 위 프레임: " + e.getStackTrace()[0]); }
            }
            case "bench" -> {
                int n = 50_000_000; int s = 0;
                for (int r = 0; r < 2; r++) { for (int i = 0; i < n; i++) s += addJava(i, 1); for (int i = 0; i < n; i++) s += add(i, 1); }
                long t0 = System.nanoTime(); for (int i = 0; i < n; i++) s += addJava(i, 1);
                long t1 = System.nanoTime(); for (int i = 0; i < n; i++) s += add(i, 1);
                long t2 = System.nanoTime();
                System.out.printf("호출 1번: 자바 메서드 %.2f ns · JNI %.2f ns (%d)%n", (t1 - t0) / (double) n, (t2 - t1) / (double) n, s & 1);
                int[] big = new int[1_000_000]; for (int i = 0; i < big.length; i++) big[i] = i & 7;
                long x = 0;
                for (int r = 0; r < 50; r++) { x += sumJava(big); x += sumCopy(big); x += sumCritical(big); }
                int reps = 200;
                long u0 = System.nanoTime(); for (int r = 0; r < reps; r++) x += sumJava(big);
                long u1 = System.nanoTime(); for (int r = 0; r < reps; r++) x += sumCopy(big);
                long u2 = System.nanoTime(); for (int r = 0; r < reps; r++) x += sumCritical(big);
                long u3 = System.nanoTime();
                System.out.printf("int 100만 개 합: 자바 루프 %.0f µs · JNI GetIntArrayElements %.0f µs · JNI Critical %.0f µs (%d)%n",
                        (u1 - u0) / 1e3 / reps, (u2 - u1) / 1e3 / reps, (u3 - u2) / 1e3 / reps, x & 1);
            }
            case "crash" -> { System.out.println("C에서 널 포인터를 읽으면…"); System.out.flush(); System.out.println(crash()); System.out.println("(여기는 오지 않아요)"); }
            case "load" -> System.out.println("loadLibrary 성공, add = " + add(1, 1));
        }
    }
}
