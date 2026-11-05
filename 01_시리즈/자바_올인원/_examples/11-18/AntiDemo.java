import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-18 스트림 안티패턴과 디버깅 — ①~⑨ */
public class AntiDemo {
    /** 검사 예외를 던질 수 있는 함수 */
    @FunctionalInterface interface ThrowingFunction<T, R> { R apply(T t) throws Exception; }

    static <T, R> Function<T, R> unchecked(ThrowingFunction<T, R> f) {
        return t -> {
            try { return f.apply(t); }
            catch (IOException e) { throw new UncheckedIOException(e); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new RuntimeException(e); }
        };
    }

    /** 성공 또는 실패를 담는 결과 */
    record Result<T>(String input, T value, Exception error) {
        boolean ok() { return error == null; }
        static <T, R> Function<T, Result<R>> of(ThrowingFunction<T, R> f) {
            return t -> { try { return new Result<>(String.valueOf(t), f.apply(t), null); } catch (Exception e) { return new Result<>(String.valueOf(t), null, e); } };
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("anti");
        Files.writeString(dir.resolve("a.txt"), "에이");
        Files.writeString(dir.resolve("c.txt"), "씨");
        List<Path> paths = List.of(dir.resolve("a.txt"), dir.resolve("b.txt"), dir.resolve("c.txt"));   // b.txt는 없음

        // ① 검사 예외: 감싸서 던지면 파이프라인이 그 자리에서 멈춰요
        List<String> processed = new ArrayList<>();
        try {
            paths.stream().map(unchecked(Files::readString)).peek(processed::add).toList();
        } catch (UncheckedIOException e) {
            System.out.println("① unchecked로 감싸기 → " + e.getClass().getSimpleName() + "(" + e.getCause().getClass().getSimpleName() + ") · 그 전에 처리된 것 " + processed);
        }

        // ② 결과 객체로 받으면: 실패도 데이터로
        Map<Boolean, List<Result<String>>> parts = paths.stream().map(Result.of(Files::readString)).collect(Collectors.partitioningBy(Result::ok));
        System.out.println("② 성공 " + parts.get(true).stream().map(Result::value).toList()
                + " · 실패 " + parts.get(false).stream().map(r -> Path.of(r.input()).getFileName() + ":" + r.error().getClass().getSimpleName()).toList());

        // ③ sorted().findFirst() vs min()
        List<Integer> big = IntStream.range(0, 1_000_000).map(i -> (int) ((long) i * 2_654_435_761L % 1_000_000_007)).boxed().toList();   // 섞인 정수(곱셈 해시)
        for (int r = 0; r < 3; r++) {
            long t0 = System.nanoTime(); int a = big.stream().sorted().findFirst().orElseThrow();
            long t1 = System.nanoTime(); int b = big.stream().min(Comparator.naturalOrder()).orElseThrow();
            long t2 = System.nanoTime();
            if (r == 2) System.out.printf("③ 100만 개 최솟값: sorted().findFirst() %.1f ms · min() %.1f ms (같은 값 %b)%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6, a == b);
        }

        // ④ count() > 0 vs anyMatch: 조건을 몇 번 부르나
        int[] c1 = {0}, c2 = {0};
        boolean x1 = big.stream().filter(v -> { c1[0]++; return v % 2 == 0; }).count() > 0;
        boolean x2 = big.stream().anyMatch(v -> { c2[0]++; return v % 2 == 0; });
        System.out.println("④ \"짝수가 있나?\": filter().count() > 0 → 조건 " + String.format("%,d", c1[0]) + "번 · anyMatch → " + c2[0] + "번 (답 같음 " + (x1 == x2) + ")");

        // ⑤ 스트림 안의 스트림(이중 반복) vs 집합 조회
        List<Integer> orders = IntStream.range(0, 20_000).map(i -> i * 3).boxed().toList();
        List<Integer> blocked = IntStream.range(0, 20_000).map(i -> i * 5).boxed().toList();
        long n0 = System.nanoTime();
        long k1 = orders.stream().filter(o -> blocked.stream().anyMatch(o::equals)).count();
        long n1 = System.nanoTime();
        Set<Integer> blockedSet = new HashSet<>(blocked);
        long k2 = orders.stream().filter(blockedSet::contains).count();
        long n2 = System.nanoTime();
        System.out.printf("⑤ 2만 × 2만 걸러내기: 안쪽 stream().anyMatch %.0f ms · HashSet.contains %.1f ms (결과 %d·%d)%n", (n1 - n0) / 1e6, (n2 - n1) / 1e6, k1, k2);

        // ⑥ peek으로 단계 사이 엿보기
        List<String> trace = new ArrayList<>();
        List<String> res = Stream.of("kiwi", "Apple", "fig", "banana")
                .peek(s -> trace.add("in:" + s))
                .filter(s -> s.length() > 3).peek(s -> trace.add("filtered:" + s))
                .map(String::toLowerCase).peek(s -> trace.add("mapped:" + s))
                .sorted().toList();
        System.out.println("⑥ 결과 " + res + "\n   peek 기록 " + trace);

        // ⑦ 긴 체인 안에서 예외가 나면 스택 트레이스는?
        try {
            Stream.of("10", "20", "x", "40").map(String::trim).filter(s -> !s.isEmpty()).map(Integer::parseInt).map(v -> v * 2).toList();
        } catch (NumberFormatException e) {
            System.out.println("⑦ " + e.getMessage() + " — 스택 맨 위 6줄:");
            Arrays.stream(e.getStackTrace()).limit(6).forEach(el -> System.out.println("   at " + el));
        }

        // ⑧ 같은 일, 스트림 vs 반복문: 인덱스와 이웃을 볼 때
        int[] temps = {18, 21, 25, 31, 24, 33, 19};
        List<Integer> risesStream = IntStream.range(1, temps.length).filter(i -> temps[i] > temps[i - 1]).boxed().toList();
        List<Integer> risesLoop = new ArrayList<>();
        for (int i = 1; i < temps.length; i++) if (temps[i] > temps[i - 1]) risesLoop.add(i);
        System.out.println("⑧ 전날보다 오른 날의 인덱스: 스트림 " + risesStream + " · 반복문 " + risesLoop);

        // ⑨ 결과를 모았다가 다시 스트림으로(불필요한 중간 컬렉션)
        long allocA, allocB;
        var mx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long a0 = mx.getThreadAllocatedBytes(tid);
        long s1 = big.stream().filter(v -> v % 3 == 0).toList().stream().mapToLong(Integer::longValue).sum();
        long a1 = mx.getThreadAllocatedBytes(tid);
        long s2 = big.stream().filter(v -> v % 3 == 0).mapToLong(Integer::longValue).sum();
        long a2 = mx.getThreadAllocatedBytes(tid);
        System.out.printf("⑨ toList().stream()으로 끊었다 잇기: 할당 %,d KB · 한 번에 %,d KB (합 같음 %b)%n", (a1 - a0) >> 10, (a2 - a1) >> 10, s1 == s2);

        for (Path p : paths) Files.deleteIfExists(p);
        Files.delete(dir);
    }
}
