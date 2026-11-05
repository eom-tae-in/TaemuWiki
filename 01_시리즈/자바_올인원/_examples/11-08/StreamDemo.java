import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** 11-08 Stream API 개요 — ①~⑨ */
public class StreamDemo {
    record Person(String name, int age, String city) {}

    public static void main(String[] args) throws Exception {
        List<Person> people = List.of(new Person("민지", 31, "서울"), new Person("준호", 17, "부산"),
                new Person("서연", 24, "서울"), new Person("도윤", 45, "대전"), new Person("하은", 19, "서울"));

        // ① 같은 일: 서울에 사는 성인의 이름을 나이순으로
        List<Person> adults = new ArrayList<>();
        for (Person p : people) if (p.city().equals("서울") && p.age() >= 20) adults.add(p);
        adults.sort(Comparator.comparingInt(Person::age));
        List<String> byLoop = new ArrayList<>();
        for (Person p : adults) byLoop.add(p.name());
        List<String> byStream = people.stream()
                .filter(p -> p.city().equals("서울"))
                .filter(p -> p.age() >= 20)
                .sorted(Comparator.comparingInt(Person::age))
                .map(Person::name)
                .toList();
        System.out.println("① for문 " + byLoop + " · 스트림 " + byStream);

        // ② 게으름: 최종 연산이 없으면 아무 일도 안 일어나요
        Stream<String> lazy = people.stream().map(p -> { System.out.print("[map " + p.name() + "] "); return p.name(); });
        System.out.println("② 최종 연산 전: (아무 출력 없음)");
        System.out.print("   최종 연산 toList() → ");
        List<String> names = lazy.toList();
        System.out.println(names.size() + "개");
        System.out.print("   최종 연산 count() → ");
        long cnt = people.stream().map(p -> { System.out.print("[map " + p.name() + "] "); return p.name(); }).count();
        System.out.println(cnt + "개 (map이 한 번도 안 불림)");

        // ③ 원소 하나씩 끝까지: 단계별이 아니라 수직으로
        System.out.print("③ ");
        people.stream()
                .filter(p -> { System.out.print("F(" + p.name() + ") "); return p.age() >= 20; })
                .map(p -> { System.out.print("M(" + p.name() + ") "); return p.name(); })
                .forEach(n -> System.out.print("E(" + n + ") "));
        System.out.println();

        // ④ 한 번만 쓸 수 있어요
        Stream<Person> once = people.stream();
        once.count();
        try { once.count(); } catch (IllegalStateException e) { System.out.println("④ 두 번째 사용 → " + e.getMessage()); }

        // ⑤ 원본은 그대로
        List<Integer> src = new ArrayList<>(List.of(3, 1, 2));
        List<Integer> sorted = src.stream().sorted().map(x -> x * 10).toList();
        System.out.println("⑤ 원본 " + src + " · 결과 " + sorted);

        // ⑥ 무한 스트림 + 단락 연산
        List<Integer> powers = Stream.iterate(1, x -> x * 2).limit(10).toList();
        Optional<Integer> firstBig = Stream.iterate(1, x -> x * 3).filter(x -> x > 1000).findFirst();
        System.out.println("⑥ 2의 거듭제곱 10개 " + powers + " · 1000보다 큰 첫 3의 거듭제곱 " + firstBig.orElseThrow());

        // ⑦ 소스를 건드리면(간섭) 안 돼요
        List<Integer> nums = new ArrayList<>(List.of(1, 2, 3));
        try { nums.stream().forEach(x -> { if (x == 2) nums.add(99); }); }
        catch (ConcurrentModificationException e) { System.out.println("⑦ 순회 중 소스에 add → ConcurrentModificationException, 리스트는 " + nums); }

        // ⑧ 파일 스트림은 닫아야 해요
        Path tmp = Files.createTempFile("lines", ".txt");
        Files.write(tmp, List.of("a", "bb", "ccc"));
        long fdBefore = openFds();
        for (int i = 0; i < 200; i++) Files.lines(tmp).count();           // 닫지 않음
        long fdLeak = openFds();
        for (int i = 0; i < 200; i++) try (Stream<String> s = Files.lines(tmp)) { s.count(); }
        long fdClosed = openFds();
        System.gc(); Thread.sleep(300);
        long fdAfterGc = openFds();
        System.out.println("⑧ 열린 파일 수: 처음 " + fdBefore + " → 닫지 않고 200번 " + fdLeak + " → try로 200번 더 " + fdClosed + " → GC 뒤 " + fdAfterGc);
        try (Stream<String> s = Files.lines(tmp).onClose(() -> System.out.println("   onClose 실행됨"))) {
            System.out.println("   글자 수 합 " + s.mapToInt(String::length).sum());
        }
        Files.delete(tmp);

        // ⑨ 같은 합계: for · IntStream · Stream<Integer> (1천만, 첫 번째와 다섯 번째 측정)
        int[] arr = IntStream.range(0, 10_000_000).map(i -> i % 100).toArray();
        List<Integer> boxed = Arrays.stream(arr).boxed().toList();
        long a = 0, b = 0, c = 0, ta = 0, tb = 0, tc = 0;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            long s1 = 0; for (int v : arr) if (v % 2 == 0) s1 += v * 3L;
            long t1 = System.nanoTime();
            long s2 = Arrays.stream(arr).filter(v -> v % 2 == 0).mapToLong(v -> v * 3L).sum();
            long t2 = System.nanoTime();
            long s3 = boxed.stream().filter(v -> v % 2 == 0).mapToLong(v -> v * 3L).sum();
            long t3 = System.nanoTime();
            a = s1; b = s2; c = s3; ta = t1 - t0; tb = t2 - t1; tc = t3 - t2;
            if (round == 0) System.out.printf("⑨ 첫 번째: for %.1f ms · IntStream %.1f ms · List<Integer>.stream() %.1f ms%n", ta / 1e6, tb / 1e6, tc / 1e6);
        }
        System.out.printf("   다섯 번째: for %.1f ms · IntStream %.1f ms · List<Integer>.stream() %.1f ms (합 %d %d %d)%n", ta / 1e6, tb / 1e6, tc / 1e6, a, b, c);
    }

    static long openFds() {
        try (Stream<Path> s = Files.list(Path.of("/proc/self/fd"))) { return s.count(); }
        catch (IOException e) { return -1; }
    }
}
