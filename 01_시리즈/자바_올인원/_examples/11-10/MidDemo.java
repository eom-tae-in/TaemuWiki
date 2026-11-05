import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-10 중간 연산 총정리 — ①~⑫ */
public class MidDemo {
    record Order(String id, String customer, List<String> items, int amount) {}
    record Word(String text, int len) {}

    public static void main(String[] args) {
        List<Order> orders = List.of(
                new Order("o1", "민지", List.of("펜", "노트"), 12_000),
                new Order("o2", "준호", List.of("노트"), 3_000),
                new Order("o3", "민지", List.of("가방", "펜", "필통"), 55_000),
                new Order("o4", "서연", List.of(), 0));

        // ① filter와 map
        System.out.println("① 1만 원 이상 주문 id=" + orders.stream().filter(o -> o.amount() >= 10_000).map(Order::id).toList()
                + " · 금액 합(mapToInt)=" + orders.stream().mapToInt(Order::amount).sum());

        // ② map vs flatMap
        List<List<String>> nested = orders.stream().map(Order::items).toList();
        List<String> flat = orders.stream().flatMap(o -> o.items().stream()).toList();
        System.out.println("② map → " + nested + "\n   flatMap → " + flat
                + "\n   문장 → 단어 " + Stream.of("자바 스트림", "중간 연산 정리").flatMap(s -> Arrays.stream(s.split(" "))).toList());

        // ③ mapMulti(16): 원소 하나에서 0~n개를 직접 밀어 넣기
        List<String> mm = orders.stream().<String>mapMulti((o, sink) -> {
            for (String item : o.items()) if (!item.equals("노트")) sink.accept(o.id() + ":" + item);
        }).toList();
        System.out.println("③ mapMulti → " + mm);

        // ④ distinct: equals/hashCode 기준, 처음 나온 순서 유지
        System.out.println("④ distinct → " + Stream.of("b", "a", "b", "c", "a").distinct().toList()
                + " · 레코드 distinct → " + Stream.of(new Word("hi", 2), new Word("hi", 2), new Word("yo", 2)).distinct().count() + "개"
                + " · 고객 기준 첫 주문 → " + orders.stream().filter(distinctBy(Order::customer)).map(Order::id).toList());

        // ⑤ sorted: 자연 순서, 비교자, 안정 정렬, Comparable 아님
        System.out.println("⑤ sorted → " + Stream.of(3, 1, 2).sorted().toList()
                + " · 금액 내림차순 → " + orders.stream().sorted(Comparator.comparingInt(Order::amount).reversed()).map(Order::id).toList()
                + " · 길이순(안정) → " + Stream.of("bb", "a", "cc", "d").sorted(Comparator.comparingInt(String::length)).toList());
        Stream<Object> notComparable = Stream.of(new Object(), new Object()).sorted();
        System.out.println("   Comparable 아닌 원소 sorted: 여기까진 괜찮음 → toList()에서 " + attempt(notComparable::toList));

        // ⑥ limit·skip: 페이지 나누기
        List<Integer> nums = IntStream.rangeClosed(1, 10).boxed().toList();
        int page = 2, size = 3;
        System.out.println("⑥ 2페이지(3개씩) → " + nums.stream().skip((long) (page - 1) * size).limit(size).toList()
                + " · limit(0) → " + nums.stream().limit(0).toList());

        // ⑦ takeWhile·dropWhile(9) vs filter
        List<Integer> temps = List.of(18, 21, 25, 31, 24, 33, 19);
        System.out.println("⑦ filter(<30) → " + temps.stream().filter(t -> t < 30).toList()
                + " · takeWhile(<30) → " + temps.stream().takeWhile(t -> t < 30).toList()
                + " · dropWhile(<30) → " + temps.stream().dropWhile(t -> t < 30).toList());

        // ⑧ peek: 지나가는 원소 엿보기
        List<String> seen = new ArrayList<>();
        List<Integer> r = Stream.of(5, 12, 7, 20).peek(x -> seen.add("in" + x)).filter(x -> x > 6)
                .peek(x -> seen.add("ok" + x)).map(x -> x * 10).toList();
        System.out.println("⑧ peek 기록 " + seen + " → 결과 " + r);

        // ⑨ sorted는 둑: 그 앞에서는 모두 모였다가 뒤로 흘러가요
        StringBuilder log = new StringBuilder();
        Stream.of("c", "a", "b")
                .peek(x -> log.append("F").append(x).append(' '))
                .sorted()
                .peek(x -> log.append("M").append(x).append(' '))
                .forEach(x -> log.append("E").append(x).append(' '));
        System.out.println("⑨ sorted를 사이에 두면 → " + log.toString().trim());

        // ⑩ 연산 순서가 일의 양을 바꿔요
        int[] calls = new int[4];
        long n1 = IntStream.range(0, 1000).boxed().map(x -> { calls[0]++; return x * 2; }).filter(x -> x % 3 == 0).count();
        long n2 = IntStream.range(0, 1000).boxed().filter(x -> x % 3 == 0).map(x -> { calls[1]++; return x * 2; }).count();
        Comparator<Integer> counting1 = (a, b) -> { calls[2]++; return Integer.compare(a, b); };
        Comparator<Integer> counting2 = (a, b) -> { calls[3]++; return Integer.compare(a, b); };
        List<Integer> data = IntStream.range(0, 1000).map(i -> (i * 7919) % 1000).boxed().toList();
        data.stream().sorted(counting1).filter(x -> x < 50).toList();
        data.stream().filter(x -> x < 50).sorted(counting2).toList();
        System.out.println("⑩ map→filter: map " + calls[0] + "번 / filter→map: map " + calls[1] + "번 (결과 " + n1 + "·" + n2 + ")"
                + "\n   sorted→filter: 비교 " + calls[2] + "번 / filter→sorted: 비교 " + calls[3] + "번");

        // ⑪ 기본형으로 바꾸고 다시 객체로
        IntSummaryStatistics st = orders.stream().mapToInt(Order::amount).summaryStatistics();
        System.out.println("⑪ mapToInt 통계 " + st + "\n   boxed → " + IntStream.range(0, 3).boxed().toList()
                + " · mapToObj → " + IntStream.rangeClosed(1, 3).mapToObj("x"::repeat).toList());

        // ⑫ limit은 무한 스트림도 끊고, 단락이라 앞쪽만 처리
        int[] made = {0};
        List<Integer> firstEvens = Stream.iterate(1, x -> x + 1).peek(x -> made[0]++).filter(x -> x % 2 == 0).limit(3).toList();
        System.out.println("⑫ 무한 스트림에서 짝수 3개 " + firstEvens + " — 만든 원소 " + made[0] + "개");

        // ⑬ 소스가 이미 정렬·중복 없음을 알리면 sorted·distinct가 일을 건너뛰어요
        sourceFlags();
    }

    // ⑬용: compareTo·hashCode를 몇 번 불렀는지 세는 값
    static final int[] CMP = {0}, HASH = {0};
    record Item(int v) implements Comparable<Item> {
        public int compareTo(Item o) { CMP[0]++; return Integer.compare(v, o.v); }
        public int hashCode() { HASH[0]++; return Integer.hashCode(v); }
    }

    static void sourceFlags() {
        List<Item> list = IntStream.range(0, 1000).mapToObj(i -> new Item((i * 7919) % 1000)).toList();
        TreeSet<Item> tree = new TreeSet<>(list);
        HashSet<Item> hash = new HashSet<>(list);
        CMP[0] = 0; list.stream().sorted().toList(); int c1 = CMP[0];
        CMP[0] = 0; tree.stream().sorted().toList(); int c2 = CMP[0];
        HASH[0] = 0; list.stream().distinct().toList(); int h1 = HASH[0];
        HASH[0] = 0; hash.stream().distinct().toList(); int h2 = HASH[0];
        HASH[0] = 0; tree.stream().distinct().toList(); int h3 = HASH[0];
        System.out.println("⑬ sorted(): List 소스 compareTo " + c1 + "번 · TreeSet 소스 " + c2 + "번"
                + "\n   distinct(): List 소스 hashCode " + h1 + "번 · HashSet 소스 " + h2 + "번 · TreeSet 소스 " + h3 + "번");
    }

    static <T, K> Predicate<T> distinctBy(Function<T, K> key) {
        Set<K> seen = new HashSet<>();
        return t -> seen.add(key.apply(t));
    }

    static String attempt(Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }
}
