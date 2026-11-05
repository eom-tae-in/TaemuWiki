import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.stream.*;

/** 11-14 기본형 스트림 — ①~⑨ */
public class PrimDemo {
    static final com.sun.management.ThreadMXBean MX = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static long allocated() { return MX.getThreadAllocatedBytes(Thread.currentThread().threadId()); }

    public static void main(String[] args) {
        // ① 만들기와 기본 최종 연산
        int[] scores = {72, 95, 88, 61, 79};
        System.out.println("① range(0,5) " + Arrays.toString(IntStream.range(0, 5).toArray())
                + " · rangeClosed(1,5) 합 " + IntStream.rangeClosed(1, 5).sum()
                + " · Arrays.stream(int[]) 최대 " + Arrays.stream(scores).max()
                + " · 평균 " + Arrays.stream(scores).average()
                + " · iterate(1, x<100, x*3) " + Arrays.toString(IntStream.iterate(1, x -> x < 100, x -> x * 3).toArray()));

        // ② int 합은 넘쳐도 조용해요
        System.out.println("② 1~100,000 합: IntStream.sum() " + IntStream.rangeClosed(1, 100_000).sum()
                + " · asLongStream().sum() " + IntStream.rangeClosed(1, 100_000).asLongStream().sum()
                + " · mapToLong(i -> i).sum() " + IntStream.rangeClosed(1, 100_000).mapToLong(i -> i).sum());

        // ③ 빈 스트림: sum은 0, average·max는 비어 있음
        OptionalDouble emptyAvg = IntStream.empty().average();
        System.out.println("③ 빈 IntStream: sum " + IntStream.empty().sum() + " · average " + emptyAvg + " · max " + IntStream.empty().max()
                + " · getAsDouble() → " + attempt(emptyAvg::getAsDouble)
                + "\n   summaryStatistics " + Arrays.stream(scores).summaryStatistics());

        // ④ double 합: 반복문 vs DoubleStream.sum()(보정 합산)
        int n = 10_000_000;
        double loop = 0; for (int i = 0; i < n; i++) loop += 0.1;
        double viaStream = DoubleStream.generate(() -> 0.1).limit(n).sum();
        double viaReduce = DoubleStream.generate(() -> 0.1).limit(n).reduce(0, Double::sum);
        System.out.println("④ 0.1을 천만 번 더하기(정답 1,000,000): for " + loop + " · DoubleStream.sum() " + viaStream + " · reduce(0, Double::sum) " + viaReduce);

        // ⑤ 박싱 비용: 같은 계산, 시간과 할당 바이트
        List<Integer> boxedList = IntStream.range(0, n).boxed().toList();
        int[] prim = IntStream.range(0, n).toArray();
        for (int round = 0; round < 4; round++) {
            long a0 = allocated(), t0 = System.nanoTime();
            int s1 = boxedList.stream().map(x -> x * 3).filter(x -> x % 2 == 0).reduce(0, Integer::sum);
            long t1 = System.nanoTime(), a1 = allocated();
            int s2 = boxedList.stream().mapToInt(x -> x * 3).filter(x -> x % 2 == 0).sum();
            long t2 = System.nanoTime(), a2 = allocated();
            int s3 = Arrays.stream(prim).map(x -> x * 3).filter(x -> x % 2 == 0).sum();
            long t3 = System.nanoTime(), a3 = allocated();
            if (round == 0 || round == 3)
                System.out.printf("⑤ %s: Stream<Integer> %.1f ms·%,d MB · mapToInt %.1f ms·%,d MB · int[]→IntStream %.1f ms·%,d MB (합 같음 %b)%n",
                        round == 0 ? "첫 번째" : "네 번째", (t1 - t0) / 1e6, (a1 - a0) >> 20, (t2 - t1) / 1e6, (a2 - a1) >> 20, (t3 - t2) / 1e6, (a3 - a2) >> 20,
                        s1 == s2 && s2 == s3);
        }
        System.out.println("   원소 하나: Integer 객체 16바이트 + 참조 4바이트 vs int 4바이트 (리스트 자체도 Integer 천만 개를 들고 있어요)");

        // ⑥ chars(): IntStream이라 바로 출력하면 숫자
        String word = "Java";
        System.out.println("⑥ chars() 그대로 " + word.chars().boxed().toList()
                + " · mapToObj(c -> (char) c) " + word.chars().mapToObj(c -> (char) c).toList()
                + " · 대문자 개수 " + word.chars().filter(Character::isUpperCase).count());

        // ⑦ 객체 ↔ 기본형 오가기
        record Item(String name, int price) {}
        List<Item> items = List.of(new Item("펜", 1200), new Item("노트", 3500), new Item("가방", 42000));
        System.out.println("⑦ mapToInt(가격).sum " + items.stream().mapToInt(Item::price).sum()
                + " · boxed().toList() " + IntStream.of(3, 1, 2).boxed().toList()
                + " · mapToObj(\"#\"::repeat) " + IntStream.rangeClosed(1, 3).mapToObj("#"::repeat).toList()
                + " · asDoubleStream().average " + IntStream.of(1, 2).asDoubleStream().average().getAsDouble());

        // ⑧ 인덱스가 필요할 때: range로
        List<String> names = List.of("민지", "준호", "서연");
        System.out.println("⑧ 인덱스와 함께 " + IntStream.range(0, names.size()).mapToObj(i -> (i + 1) + "." + names.get(i)).toList()
                + " · 짝수 번째만 " + IntStream.range(0, names.size()).filter(i -> i % 2 == 0).mapToObj(names::get).toList());

        // ⑨ 기본형 스트림의 collect는 3인자뿐
        ArrayList<Integer> viaCollect = IntStream.range(0, 4).collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
        System.out.println("⑨ IntStream.collect(공급자, 누적자, 결합자) " + viaCollect + " · 또는 boxed().collect(…) " + IntStream.range(0, 4).boxed().collect(Collectors.toSet()));
    }

    static String attempt(java.util.function.Supplier<?> s) {
        try { return String.valueOf(s.get()); }
        catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }
}
