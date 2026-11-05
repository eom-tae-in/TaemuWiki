import java.lang.foreign.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 15-18 Unsafe의 역사와 퇴장 — sun.misc.Unsafe가 하던 일(생성자 없이 객체, 오프셋으로 필드, CAS, 힙 밖 메모리),
 * 자바 24+의 경고와 deny, 메서드 목록, VarHandle·FFM 대체와 비용.
 *   javac -d out UnsafeDemo.java && java -Dstdout.encoding=UTF-8 -cp out UnsafeDemo
 * (관찰용 코드예요. 실무 코드에서 Unsafe를 새로 쓰지 마세요.)
 */
@SuppressWarnings({ "removal", "deprecation" })
public class UnsafeDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    static class Account { int balance; String owner = "기본"; Account() { System.out.println("     (생성자 실행됨)"); } }

    static sun.misc.Unsafe unsafe() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); return (sun.misc.Unsafe) f.get(null);
    }

    public static void main(String[] a) throws Throwable {
        if (a.length > 0) { child(a[0]); return; }
        System.out.println("① Unsafe가 하던 일 (각각 --sun-misc-unsafe-memory-access=allow 로 새 JVM)");
        for (String l : run("allow", "tour")) System.out.println("   " + l);
        System.out.println("② 자바 24+ 기본값(warn)에서 처음 쓰면");
        for (String l : run(null, "offheap")) System.out.println("   " + l);
        System.out.println("③ --sun-misc-unsafe-memory-access=deny 이면");
        for (String l : run("deny", "offheap").stream().limit(2).toList()) System.out.println("   " + l);
        System.out.println("④ 내부용 jdk.internal.misc.Unsafe는?");
        try {
            Class<?> c = Class.forName("jdk.internal.misc.Unsafe");
            c.getMethod("getUnsafe").invoke(null);
        } catch (Exception e) { System.out.println("   " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        census();
        System.out.println("⑥ 대체 API와 비용 (같은 JVM, 5,000만 번)");
        for (String l : run("allow", "bench")) System.out.println("   " + l);
    }

    // ───────────── ⑤ 메서드 목록 ─────────────
    static void census() {
        System.out.println("⑤ JDK 25의 sun.misc.Unsafe 공개 메서드");
        int all = 0, removal = 0; TreeSet<String> kept = new TreeSet<>();
        for (Method m : sun.misc.Unsafe.class.getDeclaredMethods()) {
            if (!Modifier.isPublic(m.getModifiers())) continue;
            all++;
            Deprecated d = m.getAnnotation(Deprecated.class);
            if (d != null && d.forRemoval()) removal++; else kept.add(m.getName());
        }
        System.out.println("   " + all + "개 중 제거 예정(@Deprecated(forRemoval=true)) " + removal + "개 · 남은 것: " + kept);
    }

    static void child(String mode) throws Throwable {
        sun.misc.Unsafe u = unsafe();
        switch (mode) {
            case "tour" -> {
                System.out.println("allocateInstance(Account.class) — 생성자 없이 객체 만들기");
                Account acc = (Account) u.allocateInstance(Account.class);
                System.out.println("  → owner=" + acc.owner + " balance=" + acc.balance + "  (필드 초기값도 안 들어감)");
                long off = u.objectFieldOffset(Account.class.getDeclaredField("balance"));
                u.putInt(acc, off, 1000);
                System.out.println("objectFieldOffset(balance)=" + off + " → putInt로 1000 쓰기 → balance=" + acc.balance);
                boolean ok1 = u.compareAndSwapInt(acc, off, 1000, 900), ok2 = u.compareAndSwapInt(acc, off, 1000, 800);
                System.out.println("compareAndSwapInt(1000→900) " + ok1 + " · 다시(1000→800) " + ok2 + " → balance=" + acc.balance);
                long addr = u.allocateMemory(16);
                u.putLong(addr, 42L); u.putLong(addr + 8, 7L);
                System.out.println("allocateMemory(16) → 0x" + Long.toHexString(addr) + " · getLong = " + u.getLong(addr) + ", " + u.getLong(addr + 8));
                long beyond = u.getLong(addr + 16);   // 할당 범위 밖 — 검사가 없어 그냥 읽힘
                System.out.println("범위 밖 getLong(addr+16) → 예외 없음(어떤 값이든 읽힘)" + (beyond == beyond ? "" : ""));
                u.freeMemory(addr);
                System.out.println("freeMemory 뒤에도 getLong(addr) 호출 가능 — 해제된 메모리를 읽어도 막는 장치 없음");
            }
            case "offheap" -> {
                long addr = u.allocateMemory(8); u.putLong(addr, 1L);
                System.out.println("putLong 결과 = " + u.getLong(addr)); u.freeMemory(addr);
            }
            case "bench" -> {
                Account acc = new Account();
                long off = u.objectFieldOffset(Account.class.getDeclaredField("balance"));
                AtomicInteger ai = new AtomicInteger();
                int n = 50_000_000; int s = 0;
                for (int r = 0; r < 2; r++) for (int i = 0; i < n / 5; i++) { s += u.getAndAddInt(acc, off, 1); s += (int) BALANCE.getAndAdd(acc, 1); s += ai.getAndIncrement(); }
                long t0 = System.nanoTime(); for (int i = 0; i < n; i++) s += u.getAndAddInt(acc, off, 1);
                long t1 = System.nanoTime(); for (int i = 0; i < n; i++) s += (int) BALANCE.getAndAdd(acc, 1);
                long t2 = System.nanoTime(); for (int i = 0; i < n; i++) s += ai.getAndIncrement();
                long t3 = System.nanoTime();
                System.out.printf("원자적 더하기: Unsafe.getAndAddInt %.2f ns · VarHandle.getAndAdd %.2f ns · AtomicInteger %.2f ns (%d)%n", (t1 - t0) / (double) n, (t2 - t1) / (double) n, (t3 - t2) / (double) n, s & 1);
                int len = 1_000_000;
                long addr = u.allocateMemory(len * 8L);
                try (Arena arena = Arena.ofConfined()) {
                    MemorySegment seg = arena.allocate(ValueLayout.JAVA_LONG, len);
                    long x = 0;
                    for (int r = 0; r < 30; r++) { x += fillU(u, addr, len); x += fillS(seg, len); }
                    long v0 = System.nanoTime(); for (int r = 0; r < 100; r++) x += fillU(u, addr, len);
                    long v1 = System.nanoTime(); for (int r = 0; r < 100; r++) x += fillS(seg, len);
                    long v2 = System.nanoTime();
                    System.out.printf("힙 밖 long 100만 개 쓰고 읽기: Unsafe %.0f µs · MemorySegment %.0f µs (%d)%n", (v1 - v0) / 1e3 / 100, (v2 - v1) / 1e3 / 100, x & 1);
                }
                u.freeMemory(addr);
            }
        }
    }
    static final VarHandle BALANCE;
    static { try { BALANCE = MethodHandles.lookup().findVarHandle(Account.class, "balance", int.class); } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); } }
    static long fillU(sun.misc.Unsafe u, long addr, int n) { for (int i = 0; i < n; i++) u.putLong(addr + 8L * i, i); long s = 0; for (int i = 0; i < n; i++) s += u.getLong(addr + 8L * i); return s; }
    static long fillS(MemorySegment m, int n) { for (int i = 0; i < n; i++) m.setAtIndex(ValueLayout.JAVA_LONG, i, i); long s = 0; for (int i = 0; i < n; i++) s += m.getAtIndex(ValueLayout.JAVA_LONG, i); return s; }

    static List<String> run(String access, String mode) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
        if (access != null) c.add("--sun-misc-unsafe-memory-access=" + access);
        c.addAll(List.of("-cp", System.getProperty("java.class.path"), "UnsafeDemo", mode));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
}
