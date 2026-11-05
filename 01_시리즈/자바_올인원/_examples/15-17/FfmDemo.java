import java.lang.foreign.*;
import java.lang.invoke.*;
import java.nio.file.*;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;

/**
 * 15-17 Foreign Function & Memory API — C 코드 없이 libc 부르기(strlen·getpid·div·qsort 콜백),
 * 힙 밖 메모리의 안전장치(범위·수명·스레드), 구조체 레이아웃, 호출 비용, 제한된 메서드 경고.
 *   javac -d out FfmDemo.java && java --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 -cp out FfmDemo
 */
public class FfmDemo {
    static final Linker LINKER = Linker.nativeLinker();
    static final SymbolLookup LIBC = LINKER.defaultLookup();

    public static void main(String[] a) throws Throwable {
        if (a.length > 0 && a[0].equals("warn")) { LINKER.downcallHandle(LIBC.find("getpid").orElseThrow(), FunctionDescriptor.of(JAVA_INT)); System.out.println("downcallHandle 만들기 성공"); return; }
        calls();
        memory();
        struct();
        cost();
        warn();
    }

    // ───────────── ① libc 함수 부르기 ─────────────
    static void calls() throws Throwable {
        System.out.println("① C 코드 없이 libc 함수 부르기");
        MethodHandle strlen = LINKER.downcallHandle(LIBC.find("strlen").orElseThrow(), FunctionDescriptor.of(JAVA_LONG, ADDRESS));
        MethodHandle getpid = LINKER.downcallHandle(LIBC.find("getpid").orElseThrow(), FunctionDescriptor.of(JAVA_INT));
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment s = arena.allocateFrom("자바 FFM");                     // 자바 String → C 문자열(UTF-8, 끝에 0)
            System.out.println("   strlen(\"자바 FFM\") = " + (long) strlen.invokeExact(s) + " 바이트 · 세그먼트 크기 " + s.byteSize());
        }
        System.out.println("   getpid() = " + (int) getpid.invokeExact() + " · ProcessHandle.current().pid() = " + ProcessHandle.current().pid());

        // qsort — C가 자바 비교 함수를 다시 부르는 콜백(upcall)
        MethodHandle qsort = LINKER.downcallHandle(LIBC.find("qsort").orElseThrow(), FunctionDescriptor.ofVoid(ADDRESS, JAVA_LONG, JAVA_LONG, ADDRESS));
        MethodHandle cmp = MethodHandles.lookup().findStatic(FfmDemo.class, "compare", MethodType.methodType(int.class, MemorySegment.class, MemorySegment.class));
        int[] calls = new int[1]; CALLS = calls;
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment fp = LINKER.upcallStub(cmp, FunctionDescriptor.of(JAVA_INT, ADDRESS.withTargetLayout(JAVA_INT), ADDRESS.withTargetLayout(JAVA_INT)), arena);
            MemorySegment arr = arena.allocateFrom(JAVA_INT, 5, 3, 9, 1, 7, 2);
            qsort.invokeExact(arr, 6L, 4L, fp);
            System.out.println("   qsort(자바 비교 함수) → " + Arrays.toString(arr.toArray(JAVA_INT)) + " · 비교 함수가 불린 횟수 " + calls[0]);
        }
    }
    static int[] CALLS;
    static int compare(MemorySegment x, MemorySegment y) { CALLS[0]++; return Integer.compare(x.get(JAVA_INT, 0), y.get(JAVA_INT, 0)); }

    // ───────────── ② 힙 밖 메모리의 안전장치 ─────────────
    static void memory() throws Exception {
        System.out.println("② 힙 밖 메모리(MemorySegment)의 안전장치");
        MemorySegment kept;
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment seg = arena.allocate(JAVA_INT, 100);                     // int 100개 = 400 B, 0으로 채워짐
            for (int i = 0; i < 100; i++) seg.setAtIndex(JAVA_INT, i, i * i);
            System.out.println("   400 B 할당 · [99] = " + seg.getAtIndex(JAVA_INT, 99) + " · 주소 0x" + Long.toHexString(seg.address()));
            try { seg.getAtIndex(JAVA_INT, 100); } catch (IndexOutOfBoundsException e) { System.out.println("   범위 밖 [100] → " + e.getClass().getSimpleName()); }
            Thread t = new Thread(() -> { try { seg.get(JAVA_INT, 0); } catch (WrongThreadException e) { System.out.println("   다른 스레드에서 읽기 → " + e.getClass().getSimpleName()); } });
            t.start(); t.join();
            kept = seg;
        }
        try { kept.get(JAVA_INT, 0); } catch (IllegalStateException e) { System.out.println("   Arena를 닫은 뒤 읽기 → IllegalStateException: " + e.getMessage()); }
        try (Arena shared = Arena.ofShared()) {
            MemorySegment seg = shared.allocate(8);
            Thread t = new Thread(() -> seg.set(JAVA_LONG, 0, 42L)); t.start(); t.join();
            System.out.println("   Arena.ofShared()면 다른 스레드도 OK → " + seg.get(JAVA_LONG, 0));
        }
        MemorySegment heap = MemorySegment.ofArray(new int[] { 10, 20, 30 });
        System.out.println("   자바 배열도 세그먼트로: heap.isNative() = " + heap.isNative() + " · [2] = " + heap.getAtIndex(JAVA_INT, 2));
    }

    // ───────────── ③ 구조체 — div()가 돌려주는 div_t ─────────────
    static void struct() throws Throwable {
        System.out.println("③ 구조체를 값으로 돌려받기 — div_t div(int, int)");
        StructLayout DIV_T = MemoryLayout.structLayout(JAVA_INT.withName("quot"), JAVA_INT.withName("rem"));
        VarHandle QUOT = DIV_T.varHandle(MemoryLayout.PathElement.groupElement("quot"));
        VarHandle REM = DIV_T.varHandle(MemoryLayout.PathElement.groupElement("rem"));
        MethodHandle div = LINKER.downcallHandle(LIBC.find("div").orElseThrow(), FunctionDescriptor.of(DIV_T, JAVA_INT, JAVA_INT));
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment r = (MemorySegment) div.invokeExact((SegmentAllocator) arena, 17, 5);
            System.out.println("   div(17, 5) → quot=" + (int) QUOT.get(r, 0L) + " rem=" + (int) REM.get(r, 0L) + " · 레이아웃 " + DIV_T + " (" + DIV_T.byteSize() + " B)");
        }
    }

    // ───────────── ④ 비용 ─────────────
    static int addJava(int x, int y) { return x + y; }
    static void cost() throws Throwable {
        System.out.println("④ 호출 비용 (같은 JVM, 5,000만 번) — 직접 빌드한 plain.c의 add·sum");
        Path w = Files.createTempDirectory("ffm"), so = w.resolve("libplain.so");
        Process p = new ProcessBuilder("gcc", "-shared", "-fPIC", "-O2", "-o", so.toString(), Path.of("native/plain.c").toAbsolutePath().toString()).inheritIO().start();
        if (p.waitFor() != 0) { System.out.println("   (gcc 없음 — 건너뜀)"); return; }
        SO = so;
        {
            MethodHandle add = H.ADD, addCrit = H.ADD_CRIT, addLocal = LINKER.downcallHandle(H.PLAIN.find("add").orElseThrow(), FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT));
            int n = 50_000_000; int s = 0;
            for (int r = 0; r < 2; r++) for (int i = 0; i < n; i++) { s += addJava(i, 1); s += (int) H.ADD.invokeExact(i, 1); s += (int) H.ADD_CRIT.invokeExact(i, 1); s += (int) addLocal.invokeExact(i, 1); }
            long t0 = System.nanoTime(); for (int i = 0; i < n; i++) s += addJava(i, 1);
            long t1 = System.nanoTime(); for (int i = 0; i < n; i++) s += (int) H.ADD.invokeExact(i, 1);
            long t2 = System.nanoTime(); for (int i = 0; i < n; i++) s += (int) H.ADD_CRIT.invokeExact(i, 1);
            long t3 = System.nanoTime(); for (int i = 0; i < n; i++) s += (int) addLocal.invokeExact(i, 1);
            long t4 = System.nanoTime();
            System.out.printf("   add 1번: 자바 %.2f ns · FFM(static final 핸들) %.2f ns · FFM critical %.2f ns · FFM(지역 변수 핸들) %.2f ns (%d)%n",
                    (t1 - t0) / (double) n, (t2 - t1) / (double) n, (t3 - t2) / (double) n, (t4 - t3) / (double) n, s & 1);

            MethodHandle sum = H.SUM, sumHeap = H.SUM_HEAP;
            int len = 1_000_000; int[] big = new int[len]; for (int i = 0; i < len; i++) big[i] = i & 7;
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment off = arena.allocate(JAVA_INT, len); MemorySegment.copy(big, 0, off, JAVA_INT, 0, len);
                MemorySegment onHeap = MemorySegment.ofArray(big);
                long x = 0; int reps = 200;
                for (int r = 0; r < 50; r++) { x += sumJava(big); x += (long) H.SUM.invokeExact(off, len); x += (long) H.SUM_HEAP.invokeExact(onHeap, len); x += sumSeg(off, len); }
                long u0 = System.nanoTime(); for (int r = 0; r < reps; r++) x += sumJava(big);
                long u1 = System.nanoTime(); for (int r = 0; r < reps; r++) x += (long) H.SUM.invokeExact(off, len);
                long u2 = System.nanoTime(); for (int r = 0; r < reps; r++) x += (long) H.SUM_HEAP.invokeExact(onHeap, len);
                long u3 = System.nanoTime(); for (int r = 0; r < reps; r++) x += sumSeg(off, len);
                long u4 = System.nanoTime();
                System.out.printf("   int 100만 개 합: 자바 배열 루프 %.0f µs · C sum(힙 밖) %.0f µs · C sum(자바 배열 직접, critical) %.0f µs · 자바로 힙 밖 읽기 %.0f µs (%d)%n",
                        (u1 - u0) / 1e3 / reps, (u2 - u1) / 1e3 / reps, (u3 - u2) / 1e3 / reps, (u4 - u3) / 1e3 / reps, x & 1);
            }
        }
    }
    static Path SO;
    /** 핸들을 static final에 두어야 JIT이 상수로 보고 호출을 최적화해요(15-07) */
    static final class H {
        static final SymbolLookup PLAIN = SymbolLookup.libraryLookup(SO, Arena.global());
        static final MethodHandle ADD = LINKER.downcallHandle(PLAIN.find("add").orElseThrow(), FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT));
        static final MethodHandle ADD_CRIT = LINKER.downcallHandle(PLAIN.find("add").orElseThrow(), FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT), Linker.Option.critical(false));
        static final MethodHandle SUM = LINKER.downcallHandle(PLAIN.find("sum").orElseThrow(), FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT));
        static final MethodHandle SUM_HEAP = LINKER.downcallHandle(PLAIN.find("sum").orElseThrow(), FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_INT), Linker.Option.critical(true));
    }
    static long sumJava(int[] a) { long s = 0; for (int v : a) s += v; return s; }
    static long sumSeg(MemorySegment m, int n) { long s = 0; for (int i = 0; i < n; i++) s += m.getAtIndex(JAVA_INT, i); return s; }

    // ───────────── ⑤ 제한된 메서드 경고 ─────────────
    static void warn() throws Exception {
        System.out.println("⑤ --enable-native-access 없이 downcallHandle을 만들면 (새 JVM)");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "FfmDemo", "warn").redirectErrorStream(true).start();
        new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).forEach(l -> System.out.println("   " + l));
        p.waitFor();
    }
}
