import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;
import java.util.stream.*;

/** 11-16 Stream Gatherers — ①~⑩ */
public class GatherDemo {
    public static void main(String[] args) {
        // ① windowFixed: 고정 크기로 묶기
        System.out.println("① windowFixed(3) " + Stream.of(1, 2, 3, 4, 5, 6, 7, 8).gather(Gatherers.windowFixed(3)).toList());

        // ② windowSliding: 미끄러지는 창 → 이동 평균
        List<Integer> sales = List.of(10, 20, 30, 40, 50, 60);
        System.out.println("② windowSliding(3) " + sales.stream().gather(Gatherers.windowSliding(3)).toList()
                + "\n   3일 이동 평균 " + sales.stream().gather(Gatherers.windowSliding(3))
                        .map(w -> w.stream().mapToInt(Integer::intValue).average().orElseThrow()).toList());

        // ③ fold와 scan
        System.out.println("③ fold(0, +) " + Stream.of(1, 2, 3, 4).gather(Gatherers.fold(() -> 0, Integer::sum)).toList()
                + " · scan(0, +) 누적 합 " + Stream.of(1, 2, 3, 4).gather(Gatherers.scan(() -> 0, Integer::sum)).toList()
                + " · scan(\"\", 이어 붙이기) " + Stream.of("a", "b", "c").gather(Gatherers.scan(() -> "", String::concat)).toList());

        // ④ mapConcurrent: 가상 스레드로 동시에, 순서는 그대로
        long t0 = System.nanoTime();
        List<String> r4 = IntStream.range(0, 8).boxed()
                .gather(Gatherers.mapConcurrent(4, i -> { sleep(200); return i + ":" + (Thread.currentThread().isVirtual() ? "가상" : "플랫폼"); }))
                .toList();
        long t1 = System.nanoTime();
        System.out.printf("④ mapConcurrent(4) 200 ms짜리 8개: %.0f ms · 결과 순서 %s%n", (t1 - t0) / 1e6, r4);

        // ⑤ 직접 만들기 1: 키 기준 중복 제거(순차, 상태 있음)
        Gatherer<String, ?, String> distinctByLength = distinctBy(String::length);
        System.out.println("⑤ 길이 기준 첫 단어만 " + Stream.of("a", "bb", "cc", "d", "eee", "ff").gather(distinctByLength).toList());

        // ⑥ 직접 만들기 2: 조건이 거짓이 된 원소까지 포함해 멈추기(단락)
        int[] made = {0};
        List<Integer> upto = Stream.iterate(1, x -> x * 2).peek(x -> made[0]++).gather(takeWhileInclusive(x -> x < 50)).toList();
        System.out.println("⑥ takeWhileInclusive(<50) " + upto + " — 무한 스트림에서 만든 원소 " + made[0] + "개 · 표준 takeWhile(<50) "
                + Stream.iterate(1, x -> x * 2).takeWhile(x -> x < 50).toList());

        // ⑦ 직접 만들기 3: 연속된 같은 값 하나로(앞 원소 기억)
        System.out.println("⑦ 연속 중복 제거 " + Stream.of(1, 1, 2, 2, 2, 3, 1, 1).gather(dedupeConsecutive()).toList()
                + " · distinct()는 " + Stream.of(1, 1, 2, 2, 2, 3, 1, 1).distinct().toList());

        // ⑧ andThen으로 잇기
        Gatherer<Integer, ?, List<Integer>> pipeline = Gatherers.<Integer>windowFixed(2).andThen(Gatherer.of((Void s, List<Integer> w, Gatherer.Downstream<? super List<Integer>> d) -> d.push(w.reversed())));
        System.out.println("⑧ windowFixed(2).andThen(뒤집기) " + Stream.of(1, 2, 3, 4, 5).gather(pipeline).toList());

        // ⑨ 병렬: 결합자가 있는 gatherer vs 순차 전용 gatherer
        Set<String> t1s = ConcurrentHashMap.newKeySet(), t2s = ConcurrentHashMap.newKeySet();
        long c1 = IntStream.range(0, 200_000).boxed().parallel().gather(mapping(x -> { t1s.add(Thread.currentThread().getName()); return x * 2; })).count();
        long c2 = IntStream.range(0, 200_000).boxed().parallel().gather(distinctBy(x -> { t2s.add(Thread.currentThread().getName()); return x % 1000; })).count();
        System.out.println("⑨ 병렬 + Gatherer.of(결합 가능) 일한 스레드 " + t1s.size() + "개(결과 " + c1 + ") · 병렬 + ofSequential 일한 스레드 " + t2s.size() + "개(결과 " + c2 + ")");

        // ⑩ 같은 일, gatherer 이전에는?
        List<Integer> nums = List.of(1, 2, 3, 4, 5, 6, 7, 8);
        List<List<Integer>> old = IntStream.range(0, (nums.size() + 2) / 3)
                .mapToObj(i -> nums.subList(i * 3, Math.min(nums.size(), i * 3 + 3))).toList();
        System.out.println("⑩ gatherer 없이 3개씩(subList 인덱스 계산) " + old + " — 소스가 리스트일 때만, 무한 스트림은 불가");
    }

    // ── 직접 만든 gatherer들 ───────────────────────────────────────────
    static <T, K> Gatherer<T, ?, T> distinctBy(Function<? super T, ? extends K> key) {
        return Gatherer.ofSequential(
                HashSet<K>::new,                                                         // 초기화: 본 키 집합
                Gatherer.Integrator.ofGreedy((seen, t, down) -> {                        // 통합: 처음 본 키면 내보냄
                    if (seen.add(key.apply(t))) return down.push(t);
                    return true;
                }));
    }

    static <T> Gatherer<T, ?, T> takeWhileInclusive(Predicate<? super T> p) {
        return Gatherer.ofSequential(Gatherer.Integrator.of((Void unused, T t, Gatherer.Downstream<? super T> down) -> {
            boolean more = down.push(t);                                                  // 일단 내보내고
            return more && p.test(t);                                                     // 조건이 거짓이면 false → 그만
        }));
    }

    static <T> Gatherer<T, ?, T> dedupeConsecutive() {
        class Last { T value; boolean has; }
        return Gatherer.ofSequential(Last::new, Gatherer.Integrator.ofGreedy((last, t, down) -> {
            if (last.has && Objects.equals(last.value, t)) return true;
            last.value = t; last.has = true;
            return down.push(t);
        }));
    }

    static <T, R> Gatherer<T, ?, R> mapping(Function<? super T, ? extends R> f) {
        return Gatherer.of(Gatherer.Integrator.ofGreedy((Void unused, T t, Gatherer.Downstream<? super R> down) -> down.push(f.apply(t))));
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }
}
