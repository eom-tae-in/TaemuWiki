import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import static java.util.stream.Collectors.*;

/** 11-13 Collectors 완전 정복 — ①~⑫ */
public class CollectDemo {
    record Emp(String name, String dept, String city, int salary, Integer bonus) {}

    static final List<Emp> EMPS = List.of(
            new Emp("민지", "개발", "서울", 6200, 300), new Emp("준호", "개발", "부산", 5400, null),
            new Emp("서연", "디자인", "서울", 4800, 200), new Emp("도윤", "개발", "서울", 7100, 500),
            new Emp("하은", "영업", "대전", 4300, 100), new Emp("지호", "디자인", "부산", 5100, null));

    public static void main(String[] args) {
        // ① 기본: 모으기, 잇기, 세기, 합·평균·요약
        System.out.println("① 부서 집합 " + EMPS.stream().map(Emp::dept).collect(toCollection(TreeSet::new))
                + " · joining " + EMPS.stream().map(Emp::name).collect(joining(", ", "[", "]"))
                + "\n   counting " + EMPS.stream().collect(counting()) + "(" + EMPS.stream().collect(counting()).getClass().getSimpleName() + ")"
                + " · summingInt " + EMPS.stream().collect(summingInt(Emp::salary))
                + " · averagingInt " + EMPS.stream().collect(averagingInt(Emp::salary))
                + "\n   summarizingInt " + EMPS.stream().collect(summarizingInt(Emp::salary)));

        // ② toMap: 중복 키, 병합 함수, 순서 있는 맵, null 값
        System.out.println("② 이름→급여 " + EMPS.stream().collect(toMap(Emp::name, Emp::salary, (a, b) -> a, LinkedHashMap::new)));
        System.out.println("   부서→이름(중복 키, 병합 없음) → " + attempt(() -> EMPS.stream().collect(toMap(Emp::dept, Emp::name))));
        System.out.println("   부서→이름(병합 a+\"/\"+b) → " + EMPS.stream().collect(toMap(Emp::dept, Emp::name, (a, b) -> a + "/" + b, TreeMap::new)));
        System.out.println("   이름→보너스(null 값) → " + attempt(() -> EMPS.stream().collect(toMap(Emp::name, Emp::bonus))));
        Map<String, Integer> withNulls = EMPS.stream().collect(HashMap::new, (m, e) -> m.put(e.name(), e.bonus()), HashMap::putAll);
        System.out.println("   collect(HashMap::new, put, putAll)로는 → 준호=" + withNulls.get("준호") + " (containsKey " + withNulls.containsKey("준호") + ")");

        // ③ groupingBy: 기본 맵, 정렬 맵, 다운스트림
        Map<String, List<String>> byDept = EMPS.stream().collect(groupingBy(Emp::dept, mapping(Emp::name, toList())));
        System.out.println("③ 부서별 이름 " + byDept + " (" + byDept.getClass().getSimpleName() + ")"
                + "\n   부서별 인원(TreeMap) " + EMPS.stream().collect(groupingBy(Emp::dept, TreeMap::new, counting()))
                + "\n   부서별 최고 연봉자 " + EMPS.stream().collect(groupingBy(Emp::dept, TreeMap::new,
                        collectingAndThen(maxBy(Comparator.comparingInt(Emp::salary)), o -> o.map(Emp::name).orElse("-"))))
                + "\n   부서→도시→인원 " + EMPS.stream().collect(groupingBy(Emp::dept, TreeMap::new, groupingBy(Emp::city, TreeMap::new, counting()))));

        // ④ filter 먼저 vs filtering(9): 빈 그룹이 남느냐
        System.out.println("④ filter→groupingBy " + EMPS.stream().filter(e -> e.salary() >= 6000).collect(groupingBy(Emp::dept, TreeMap::new, mapping(Emp::name, toList())))
                + "\n   groupingBy(filtering) " + EMPS.stream().collect(groupingBy(Emp::dept, TreeMap::new, filtering(e -> e.salary() >= 6000, mapping(Emp::name, toList())))));

        // ⑤ partitioningBy: 늘 true·false 두 칸
        System.out.println("⑤ 연봉 5000 이상? " + EMPS.stream().collect(partitioningBy(e -> e.salary() >= 5000, mapping(Emp::name, toList())))
                + " · 빈 스트림 → " + Stream.<Emp>empty().collect(partitioningBy(e -> true)));

        // ⑥ teeing(12): 한 번에 두 가지
        String range = EMPS.stream().collect(teeing(minBy(Comparator.comparingInt(Emp::salary)), maxBy(Comparator.comparingInt(Emp::salary)),
                (mn, mx) -> mn.orElseThrow().name() + "~" + mx.orElseThrow().name()));
        double avg = EMPS.stream().collect(teeing(summingInt(Emp::salary), counting(), (s, c) -> (double) s / c));
        System.out.println("⑥ teeing: 최저~최고 " + range + " · 합/개수 평균 " + avg);

        // ⑦ flatMapping(9)·reducing·collectingAndThen
        Map<String, Set<Character>> initials = EMPS.stream().collect(groupingBy(Emp::dept, TreeMap::new,
                flatMapping(e -> e.name().chars().limit(1).mapToObj(c -> (char) c), toCollection(TreeSet::new))));
        System.out.println("⑦ 부서별 이름 첫 글자 " + initials
                + " · reducing(0, salary, sum) " + EMPS.stream().collect(reducing(0, Emp::salary, Integer::sum))
                + "\n   collectingAndThen(toList, size) " + EMPS.stream().collect(collectingAndThen(toList(), List::size))
                + " · toUnmodifiableList() 결과에 add → " + attempt(() -> EMPS.stream().map(Emp::name).collect(toUnmodifiableList()).add("x")));

        // ⑧ groupingBy의 null 키
        System.out.println("⑧ 보너스로 그룹(null 있음) → " + attempt(() -> EMPS.stream().collect(groupingBy(Emp::bonus))));

        // ⑨ 직접 만든 Collector: 상위 n명 (Collector.of)
        Collector<Emp, ?, List<String>> top2 = topN(2, Comparator.comparingInt(Emp::salary), Emp::name);
        System.out.println("⑨ 상위 2명(직접 만든 컬렉터) " + EMPS.stream().collect(top2)
                + " · 병렬 " + EMPS.parallelStream().collect(top2));

        // ⑩ 컬렉터의 네 함수가 불리는 모습(순차 vs 병렬)
        traceCollect(false);
        traceCollect(true);

        // ⑪ groupingBy 맵의 순서: HashMap은 넣은 순서가 아님
        List<String> fruits = List.of("pear", "apple", "kiwi", "banana", "fig", "cherry", "grape", "melon");
        System.out.println("⑪ 길이별 그룹 HashMap 키 순서 " + fruits.stream().collect(groupingBy(String::length)).keySet()
                + " · 첫 글자별 " + fruits.stream().collect(groupingBy(s -> s.charAt(0))).keySet()
                + " · LinkedHashMap " + fruits.stream().collect(groupingBy(s -> s.charAt(0), LinkedHashMap::new, toList())).keySet());

        // ⑫ 큰 데이터: groupingBy+counting vs toMap(merge) vs 손으로 merge
        List<Integer> big = IntStream.range(0, 2_000_000).map(i -> (int) ((long) i * 7919 % 1000)).boxed().toList();
        long t0 = 0, t1 = 0, t2 = 0, t3 = 0;
        for (int round = 0; round < 3; round++) {
            t0 = System.nanoTime();
            Map<Integer, Long> g = big.stream().collect(groupingBy(x -> x, counting()));
            t1 = System.nanoTime();
            Map<Integer, Integer> m = big.stream().collect(toMap(x -> x, x -> 1, Integer::sum));
            t2 = System.nanoTime();
            Map<Integer, Integer> h = new HashMap<>();
            for (int x : big) h.merge(x, 1, Integer::sum);
            t3 = System.nanoTime();
            if (round == 2) System.out.printf("⑫ 200만 개 세기: groupingBy+counting %.1f ms · toMap(merge) %.1f ms · for+merge %.1f ms (키 %d·%d·%d개)%n",
                    (t1 - t0) / 1e6, (t2 - t1) / 1e6, (t3 - t2) / 1e6, g.size(), m.size(), h.size());
        }
    }

    static <T> Collector<T, ?, List<String>> topN(int n, Comparator<T> cmp, Function<T, String> label) {
        return Collector.<T, PriorityQueue<T>, List<String>>of(
                () -> new PriorityQueue<>(cmp),                                   // 공급자: 빈 그릇
                (pq, t) -> { pq.add(t); if (pq.size() > n) pq.poll(); },           // 누적자: 하나 넣기
                (a, b) -> { for (T t : b) { a.add(t); if (a.size() > n) a.poll(); } return a; },  // 결합자: 병렬 조각 합치기
                pq -> pq.stream().sorted(cmp.reversed()).map(label).toList());     // 마무리: 큰 순서로 이름만
    }

    static void traceCollect(boolean parallel) {
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        Collector<Integer, List<Integer>, Integer> c = Collector.of(
                () -> { log.add("S"); return new ArrayList<>(); },
                (l, x) -> { log.add("A"); l.add(x); },
                (l1, l2) -> { log.add("C"); l1.addAll(l2); return l1; },
                l -> { log.add("F"); return l.size(); });
        Stream<Integer> s = IntStream.range(0, 8).boxed();
        int r = (parallel ? s.parallel() : s).collect(c);
        Map<String, Long> counts = log.stream().collect(groupingBy(x -> x, TreeMap::new, counting()));
        System.out.println("⑩ " + (parallel ? "병렬" : "순차") + " collect: 결과 " + r + " · 호출 횟수 " + counts
                + "  (S=공급자, A=누적자, C=결합자, F=마무리)");
    }

    static String attempt(Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
}
