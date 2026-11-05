import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-15 병렬 스트림 — ①~⑩ */
public class ParDemo {
    public static void main(String[] args) throws Exception {
        // ① 누가 일하나: 공용 풀의 병렬도와 실제로 일한 스레드
        Set<String> threads = ConcurrentHashMap.newKeySet();
        IntStream.range(0, 100_000).parallel().forEach(i -> threads.add(Thread.currentThread().getName()));
        System.out.println("① 코어 " + Runtime.getRuntime().availableProcessors() + "개 · 공용 풀 병렬도 " + ForkJoinPool.commonPool().getParallelism()
                + " · 일한 스레드 " + new TreeSet<>(threads));

        // ② 소스를 어떻게 나누나: trySplit을 끝까지 해 본 조각 크기
        List<Integer> src = IntStream.range(0, 100_000).boxed().toList();
        System.out.println("② 10만 개에서 trySplit을 다섯 번 — 떼어 낸 조각 크기(남은 크기)");
        System.out.println("   ArrayList       " + peel(new ArrayList<>(src).spliterator(), 5));
        System.out.println("   IntStream.range " + peel(IntStream.range(0, 100_000).spliterator(), 5));
        System.out.println("   LinkedList      " + peel(new LinkedList<>(src).spliterator(), 5));
        System.out.println("   HashSet         " + peel(new HashSet<>(src).spliterator(), 5));
        System.out.println("   Stream.iterate  " + peel(Stream.iterate(0, x -> x + 1).spliterator(), 5));

        // ③ 큰 계산: 순차 vs 병렬
        long[] big = LongStream.range(0, 30_000_000).toArray();
        for (int r = 0; r < 3; r++) {
            long t0 = System.nanoTime();
            long s1 = Arrays.stream(big).map(x -> x * x % 1_000_003).sum();
            long t1 = System.nanoTime();
            long s2 = Arrays.stream(big).parallel().map(x -> x * x % 1_000_003).sum();
            long t2 = System.nanoTime();
            if (r == 2) System.out.printf("③ 3천만 개 제곱 나머지 합: 순차 %.1f ms · 병렬 %.1f ms (같은 합 %b)%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6, s1 == s2);
        }

        // ④ 작은 데이터: 병렬이 오히려 손해
        List<Integer> small = IntStream.range(0, 1000).boxed().toList();
        long seqT = 0, parT = 0;
        for (int r = 0; r < 2000; r++) {
            long t0 = System.nanoTime(); small.stream().mapToInt(x -> x * 2).sum(); long t1 = System.nanoTime();
            small.parallelStream().mapToInt(x -> x * 2).sum(); long t2 = System.nanoTime();
            if (r >= 1000) { seqT += t1 - t0; parT += t2 - t1; }
        }
        System.out.printf("④ 1,000개 합(1000번 평균): 순차 %.1f μs · 병렬 %.1f μs%n", seqT / 1000 / 1e3, parT / 1000 / 1e3);

        // ⑤ 소스에 따라: ArrayList vs LinkedList vs iterate (병렬)
        List<Long> arr = new ArrayList<>(LongStream.range(0, 2_000_000).boxed().toList());
        List<Long> linked = new LinkedList<>(arr);
        for (int r = 0; r < 3; r++) {
            long a0 = System.nanoTime(); long x1 = arr.parallelStream().mapToLong(ParDemo::work).sum();
            long a1 = System.nanoTime(); long x2 = linked.parallelStream().mapToLong(ParDemo::work).sum();
            long a2 = System.nanoTime(); long x3 = Stream.iterate(0L, v -> v + 1).limit(2_000_000).parallel().mapToLong(ParDemo::work).sum();
            long a3 = System.nanoTime(); long x4 = arr.stream().mapToLong(ParDemo::work).sum();
            long a4 = System.nanoTime();
            if (r == 2) System.out.printf("⑤ 200만 개: ArrayList 병렬 %.1f ms · LinkedList 병렬 %.1f ms · iterate 병렬 %.1f ms · ArrayList 순차 %.1f ms (같은 합 %b)%n",
                    (a1 - a0) / 1e6, (a2 - a1) / 1e6, (a3 - a2) / 1e6, (a4 - a3) / 1e6, x1 == x2 && x2 == x3 && x3 == x4);
        }

        // ⑥ 공유 상태: 병렬에서 바깥 리스트에 add
        int lost = 0, crashed = 0;
        for (int t = 0; t < 20; t++) {
            List<Integer> out = new ArrayList<>();
            try { IntStream.range(0, 100_000).parallel().forEach(out::add); if (out.size() != 100_000) lost++; }
            catch (ArrayIndexOutOfBoundsException e) { crashed++; }
        }
        List<Integer> good = IntStream.range(0, 100_000).parallel().boxed().toList();
        System.out.println("⑥ 병렬 forEach(out::add) 20번: 원소 잃음 " + lost + "번 · 예외 " + crashed + "번 / toList()는 " + good.size() + "개, 순서도 그대로 " + good.equals(IntStream.range(0, 100_000).boxed().toList()));

        // ⑦ 공용 풀을 막는 작업: sleep이 든 병렬 스트림
        long b0 = System.nanoTime();
        IntStream.range(0, 8).parallel().forEach(i -> sleep(200));
        long b1 = System.nanoTime();
        ForkJoinPool pool = new ForkJoinPool(8);
        pool.submit(() -> IntStream.range(0, 8).parallel().forEach(i -> sleep(200))).get();
        long b2 = System.nanoTime();
        pool.shutdown();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 8; i++) ex.submit(() -> sleep(200));
        }
        long b3 = System.nanoTime();
        System.out.printf("⑦ 200 ms 잠자는 작업 8개: 공용 풀 병렬 스트림 %.0f ms · 전용 ForkJoinPool(8) %.0f ms · 가상 스레드 %.0f ms%n",
                (b1 - b0) / 1e6, (b2 - b1) / 1e6, (b3 - b2) / 1e6);

        // ⑧ 순서를 버리면: limit·distinct·findFirst
        List<Integer> data = IntStream.range(0, 5_000_000).map(i -> (int) ((long) i * 7919 % 100_000)).boxed().toList();
        for (int r = 0; r < 3; r++) {
            long c0 = System.nanoTime(); List<Integer> o1 = data.parallelStream().distinct().limit(10).toList();
            long c1 = System.nanoTime(); List<Integer> o2 = data.parallelStream().unordered().distinct().limit(10).toList();
            long c2 = System.nanoTime();
            if (r == 2) System.out.printf("⑧ 병렬 distinct→limit(10): 순서 유지 %.1f ms %s · unordered() %.1f ms (아무 10개)%n", (c1 - c0) / 1e6, o1, (c2 - c1) / 1e6);
        }

        // ⑨ 병렬에서만 틀리는 코드: 상태 있는 람다로 중복 제거
        int wrong = 0;
        for (int t = 0; t < 10; t++) {
            Set<Integer> seenSet = new HashSet<>();
            long c = IntStream.range(0, 2_000_000).map(i -> i % 200_000).boxed().parallel().filter(seenSet::add).count();
            if (c != 200_000) wrong++;
        }
        System.out.println("⑨ 병렬 filter(HashSet::add)로 중복 제거 10번: 틀린 횟수 " + wrong + " (distinct()는 늘 "
                + IntStream.range(0, 2_000_000).map(i -> i % 200_000).parallel().distinct().count() + ")");

        // ⑩ parallel()·sequential()은 마지막 호출이 파이프라인 전체를 정해요
        Set<String> who = ConcurrentHashMap.newKeySet();
        IntStream.range(0, 50_000).parallel().map(i -> { who.add(Thread.currentThread().getName()); return i; }).sequential().sum();
        System.out.println("⑩ parallel()→map→sequential()→sum: 일한 스레드 " + who + " · 공용 풀 병렬도 속성 = "
                + System.getProperty("java.util.concurrent.ForkJoinPool.common.parallelism", "(기본값)"));
    }

    static long work(long v) { long h = v; for (int i = 0; i < 20; i++) h = h * 31 + i; return h & 0xff; }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    static <T> String peel(Spliterator<T> s, int times) {
        StringJoiner j = new StringJoiner(", ");
        for (int i = 0; i < times; i++) {
            Spliterator<T> part = s.trySplit();
            if (part == null) { j.add("더 못 나눔"); break; }
            j.add(String.valueOf(count(part)));
        }
        long rest = s.estimateSize();
        return j + "  (남은 " + (rest == Long.MAX_VALUE ? "∞" : String.valueOf(rest)) + ")";
    }

    static <T> String splitSizes(Spliterator<T> s, int depth) {
        List<Long> leaves = new ArrayList<>();
        split(s, depth, leaves);
        return leaves.toString();
    }

    static <T> void split(Spliterator<T> s, int depth, List<Long> out) {
        if (depth == 0) { out.add(s.estimateSize() == Long.MAX_VALUE ? -1 : count(s)); return; }
        Spliterator<T> left = s.trySplit();
        if (left == null) { out.add(count(s)); return; }
        split(left, depth - 1, out);
        split(s, depth - 1, out);
    }

    static <T> long count(Spliterator<T> s) { long[] n = {0}; s.forEachRemaining(x -> n[0]++); return n[0]; }
}
