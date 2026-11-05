import java.lang.management.ManagementFactory;
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EmptyStackException;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 25-02 이펙티브 자바 3판(자바 9 기준)의 조언을 JDK 25에서 다시 재 보기. */
public class EffectiveLab {

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("finalize")) {
            finalizeChild();
            return;
        }
        staticFactories();
        needlessObjects();
        obsoleteReferences();
        finalizers();
        equalsContract();
        inheritance();
        streamsToList();
        threads();
    }

    // 항목 1 — 생성자 대신 정적 팩터리: 같은 객체 돌려주기, 숨은 구현 고르기
    static void staticFactories() {
        System.out.println("① 항목 1 정적 팩터리 — 같은 객체를 돌려주거나, 입력에 따라 다른 구현을 골라요");
        System.out.println("  Boolean.valueOf(true) == Boolean.TRUE? " + (Boolean.valueOf(true) == Boolean.TRUE)
                + " | List.of() == List.of()? " + (List.of() == List.of())
                + " | Optional.empty() == Optional.empty()? " + (Optional.empty() == Optional.empty()));
        System.out.println("  Integer.valueOf(127)==valueOf(127)? " + (Integer.valueOf(127) == Integer.valueOf(127))
                + ", 128은? " + (Integer.valueOf(128) == Integer.valueOf(128)));
        System.out.println("  List.of(1,2) → " + List.of(1, 2).getClass().getSimpleName() + ", List.of(1,2,3) → "
                + List.of(1, 2, 3).getClass().getSimpleName() + " | EnumSet(DayOfWeek 7개) → "
                + EnumSet.noneOf(DayOfWeek.class).getClass().getSimpleName() + ", EnumSet(UnicodeScript "
                + Character.UnicodeScript.values().length + "개) → "
                + EnumSet.noneOf(Character.UnicodeScript.class).getClass().getSimpleName());
        System.out.println();
    }

    // 항목 6 — 불필요한 객체 만들지 않기
    static final Pattern ROMAN = Pattern.compile("^(?=.)M*(C[MD]|D?C{0,3})(X[CL]|L?X{0,3})(I[XV]|V?I{0,3})$");

    static void needlessObjects() {
        System.out.println("② 항목 6 불필요한 객체 — 정규식을 매번 컴파일하면");
        String[] inputs = {"MCMLXXVI", "MMXXVI", "XLII", "ABC", "MMMM"};
        long bad = 0, good = 0;
        int hits = 0;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 200_000; i++) if (inputs[i % 5].matches("^(?=.)M*(C[MD]|D?C{0,3})(X[CL]|L?X{0,3})(I[XV]|V?I{0,3})$")) hits++;
            long t1 = System.nanoTime();
            for (int i = 0; i < 200_000; i++) if (ROMAN.matcher(inputs[i % 5]).matches()) hits++;
            long t2 = System.nanoTime();
            bad = t1 - t0;
            good = t2 - t1;
        }
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long a0 = mx.getThreadAllocatedBytes(tid);
        for (int i = 0; i < 10_000; i++) if (inputs[i % 5].matches("^(?=.)M*(C[MD]|D?C{0,3})(X[CL]|L?X{0,3})(I[XV]|V?I{0,3})$")) hits++;
        long a1 = mx.getThreadAllocatedBytes(tid);
        for (int i = 0; i < 10_000; i++) if (ROMAN.matcher(inputs[i % 5]).matches()) hits++;
        long a2 = mx.getThreadAllocatedBytes(tid);
        System.out.printf("  String.matches(매번 컴파일) %4.0f ns/번, %5d 바이트/번 | 미리 컴파일한 Pattern %4.0f ns/번, %4d 바이트/번 (맞은 수 %d)%n",
                bad / 200_000.0, (a1 - a0) / 10_000, good / 200_000.0, (a2 - a1) / 10_000, hits);
        System.out.println();
    }

    // 항목 7 — 다 쓴 객체 참조 해제
    static final class Stack {
        Object[] elements = new Object[16];
        int size;
        final boolean clearOnPop;

        Stack(boolean clearOnPop) { this.clearOnPop = clearOnPop; }

        void push(Object e) {
            if (size == elements.length) elements = Arrays.copyOf(elements, 2 * size + 1);
            elements[size++] = e;
        }

        Object pop() {
            if (size == 0) throw new EmptyStackException();
            Object result = elements[--size];
            if (clearOnPop) elements[size] = null;   // 다 쓴 참조 해제
            return result;
        }
    }

    static void obsoleteReferences() throws Exception {
        System.out.println("③ 항목 7 다 쓴 참조 — 1MB 객체 200개를 push → 모두 pop → GC 뒤 살아남은 수");
        for (boolean clear : new boolean[] {false, true}) {
            Stack s = new Stack(clear);
            List<WeakReference<Object>> refs = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                byte[] big = new byte[1 << 20];
                refs.add(new WeakReference<>(big));
                s.push(big);
            }
            while (s.size > 0) s.pop();
            for (int i = 0; i < 3; i++) {
                System.gc();
                Thread.sleep(50);
            }
            long alive = refs.stream().filter(r -> r.get() != null).count();
            System.out.println("  pop에서 null로 지우기 " + (clear ? "함  " : "안 함") + " → 스택은 비었는데 살아 있는 객체 " + alive + "개");
            if (s.elements.length < 0) System.out.print("");   // s를 끝까지 살려 두기
        }
        System.out.println();
    }

    // 항목 8 — finalizer와 cleaner 피하기
    static final AtomicInteger FINALIZED = new AtomicInteger();
    static final Cleaner CLEANER = Cleaner.create();
    static final AtomicInteger CLEANED = new AtomicInteger();

    static final class Plain { final long[] pad = new long[2]; }

    static final class WithFinalizer {
        final long[] pad = new long[2];
        @SuppressWarnings({"deprecation", "removal"})
        @Override protected void finalize() { FINALIZED.incrementAndGet(); }
    }

    static final class WithCleaner {
        final long[] pad = new long[2];
        WithCleaner() { CLEANER.register(this, CLEANED::incrementAndGet); }
    }

    static void finalizers() throws Exception {
        System.out.println("④ 항목 8 finalizer·cleaner — 객체 50만 개를 만들고 버리는 시간(만든 뒤 GC까지)");
        Object sink = null;
        long[] best = {Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE};
        for (int round = 0; round < 3; round++) {
            for (int kind = 0; kind < 3; kind++) {
                System.gc();
                long t0 = System.nanoTime();
                for (int i = 0; i < 500_000; i++) {
                    sink = switch (kind) {
                        case 0 -> new Plain();
                        case 1 -> new WithFinalizer();
                        default -> new WithCleaner();
                    };
                }
                System.gc();
                best[kind] = Math.min(best[kind], System.nanoTime() - t0);
            }
        }
        System.out.printf("  일반 객체 %4d ms | finalize() 있는 객체 %4d ms | Cleaner 등록 객체 %4d ms%n",
                best[0] / 1_000_000, best[1] / 1_000_000, best[2] / 1_000_000);
        if (sink == null) System.out.print("");
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        for (String opt : new String[] {"--finalization=enabled", "--finalization=disabled"}) {
            Process p = new ProcessBuilder(javaBin, opt, "-Dstdout.encoding=UTF-8", "EffectiveLab.java", "finalize")
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.startsWith("Picked up")).reduce("", (a, b) -> a + b).strip();
            p.waitFor();
            System.out.println("  " + opt + " → " + out);
        }
        System.out.println();
    }

    static void finalizeChild() throws Exception {
        for (int i = 0; i < 10_000; i++) {
            new WithFinalizer();
            new WithCleaner();
        }
        for (int i = 0; i < 5; i++) {
            System.gc();
            Thread.sleep(100);
        }
        System.out.println("finalize 불린 수 " + FINALIZED.get() + ", Cleaner 동작 수 " + CLEANED.get() + " (각 10,000개 중)");
    }

    // 항목 10 — equals 규약(대칭성)
    static final class CaseInsensitiveString {
        final String s;
        CaseInsensitiveString(String s) { this.s = s; }
        @Override public boolean equals(Object o) {   // 대칭성 위반: String과도 같다고 함
            if (o instanceof CaseInsensitiveString cis) return s.equalsIgnoreCase(cis.s);
            if (o instanceof String str) return s.equalsIgnoreCase(str);
            return false;
        }
        @Override public int hashCode() { return s.toLowerCase().hashCode(); }
    }

    static void equalsContract() {
        System.out.println("⑤ 항목 10 equals 대칭성 — CaseInsensitiveString(\"Polish\")와 \"polish\"");
        CaseInsensitiveString cis = new CaseInsensitiveString("Polish");
        List<Object> withCis = new ArrayList<>(List.of(cis));
        List<Object> withStr = new ArrayList<>(List.of("polish"));
        System.out.println("  cis.equals(\"polish\") " + cis.equals("polish") + " | \"polish\".equals(cis) " + "polish".equals(cis));
        System.out.println("  [cis].equals([\"polish\"]) " + withCis.equals(withStr) + " | [\"polish\"].equals([cis]) " + withStr.equals(withCis)
                + " | [\"polish\"].contains(cis) " + withStr.contains(cis) + " | [cis].contains(\"polish\") " + withCis.contains("polish"));
        System.out.println();
    }

    // 항목 18 — 상속보다 컴포지션
    static final class InstrumentedHashSet<E> extends HashSet<E> {
        int addCount;
        @Override public boolean add(E e) { addCount++; return super.add(e); }
        @Override public boolean addAll(Collection<? extends E> c) { addCount += c.size(); return super.addAll(c); }
    }

    static final class InstrumentedSet<E> extends AbstractSet<E> {
        final Set<E> s;
        int addCount;
        InstrumentedSet(Set<E> s) { this.s = s; }
        @Override public boolean add(E e) { addCount++; return s.add(e); }
        @Override public boolean addAll(Collection<? extends E> c) { addCount += c.size(); return s.addAll(c); }
        @Override public Iterator<E> iterator() { return s.iterator(); }
        @Override public int size() { return s.size(); }
    }

    static void inheritance() {
        System.out.println("⑥ 항목 18 상속 vs 컴포지션 — 원소 3개를 addAll 한 뒤의 addCount");
        InstrumentedHashSet<String> inherit = new InstrumentedHashSet<>();
        inherit.addAll(List.of("틱", "탁", "펑"));
        InstrumentedSet<String> compose = new InstrumentedSet<>(new HashSet<>());
        compose.addAll(List.of("틱", "탁", "펑"));
        System.out.println("  HashSet 상속: " + inherit.addCount + " | 감싸기(컴포지션): " + compose.addCount);
        System.out.println();
    }

    // 항목 47 — 스트림 결과를 컬렉션으로 돌려주기 (JDK 16 Stream.toList)
    static void streamsToList() {
        System.out.println("⑦ 항목 47 스트림 결과는 컬렉션으로 — JDK 16의 Stream.toList()");
        List<Integer> a = Stream.of(1, 2).collect(Collectors.toList());
        List<Integer> b = Stream.of(1, 2).toList();
        String addA, addB, nullB, nullOf;
        try { a.add(3); addA = "가능"; } catch (UnsupportedOperationException e) { addA = "UOE"; }
        try { b.add(3); addB = "가능"; } catch (UnsupportedOperationException e) { addB = "UOE"; }
        try { Stream.of(1, null).toList(); nullB = "허용"; } catch (NullPointerException e) { nullB = "NPE"; }
        try { List.of(1, null); nullOf = "허용"; } catch (NullPointerException e) { nullOf = "NPE"; }
        System.out.println("  collect(toList()) → " + a.getClass().getSimpleName() + " 추가 " + addA + " | toList() → "
                + b.getClass().getSimpleName() + " 추가 " + addB + ", null 원소 " + nullB + " | List.of(1, null) → " + nullOf);
        System.out.println();
    }

    // 항목 80 — 스레드보다 실행자: JDK 21의 가상 스레드
    static void threads() throws Exception {
        System.out.println("⑧ 항목 80 스레드보다 실행자 — 20ms씩 기다리는 작업 500개");
        for (int round = 0; round < 2; round++) {
            long pool = time(Executors.newFixedThreadPool(20));
            long virt = time(Executors.newVirtualThreadPerTaskExecutor());
            if (round == 1) System.out.printf("  고정 스레드 풀 20개: %d ms | 작업마다 가상 스레드: %d ms%n", pool, virt);
        }
    }

    static long time(ExecutorService ex) throws Exception {
        long t0 = System.nanoTime();
        try (ex) {
            for (int i = 0; i < 500; i++) ex.submit(() -> { Thread.sleep(20); return null; });
        }
        if (!ex.awaitTermination(1, TimeUnit.SECONDS)) throw new IllegalStateException();
        return (System.nanoTime() - t0) / 1_000_000;
    }
}
