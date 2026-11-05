import java.math.BigDecimal;
import java.text.Collator;
import java.util.*;

/** Comparable(자연 순서)과 Comparator(외부 기준) — 체인, null, 오버플로, 안정성, equals와의 일관성, 계약 위반 */
public class Compare {
    record Version(int major, int minor) implements Comparable<Version> {
        private static final Comparator<Version> ORDER = Comparator.comparingInt(Version::major).thenComparingInt(Version::minor);
        @Override public int compareTo(Version o) { return ORDER.compare(this, o); }
        @Override public String toString() { return major + "." + minor; }
    }
    record Emp(String name, String dept, Integer salary) {
        @Override public String toString() { return name; }
    }

    public static void main(String[] args) {
        // ① 자연 순서: Comparable을 구현하면 sort()가 그 순서를 쓴다
        List<Version> vs = new ArrayList<>(List.of(new Version(1, 10), new Version(1, 2), new Version(0, 9)));
        Collections.sort(vs);
        System.out.println("① 버전 자연 순서 → " + vs + "  (문자열로 정렬하면 [0.9, 1.10, 1.2])");

        // ② Comparator 체인: 부서 오름차순 → 연봉 내림차순(null은 뒤로) → 이름
        List<Emp> emps = new ArrayList<>(List.of(new Emp("민수", "개발", 5000), new Emp("지영", "기획", 4800),
                new Emp("하늘", "개발", null), new Emp("도윤", "개발", 6200), new Emp("서연", "기획", 4800)));
        emps.sort(Comparator.comparing(Emp::dept)
                .thenComparing(Emp::salary, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Emp::name));
        System.out.println("② 부서 → 연봉↓(null 뒤) → 이름 → " + emps);

        // ③ 뺄셈 비교자의 오버플로
        List<Integer> nums = new ArrayList<>(List.of(1, Integer.MIN_VALUE, 0, Integer.MAX_VALUE, -1));
        nums.sort((a, b) -> a - b);
        System.out.println("③ (a, b) -> a - b 로 정렬 → " + nums);
        nums.sort(Integer::compare);
        System.out.println("   Integer::compare 로 정렬 → " + nums);

        // ④ 안정 정렬: 같은 키끼리는 원래 순서를 지킨다
        List<Emp> byName = new ArrayList<>(emps);
        byName.sort(Comparator.comparing(Emp::name));
        byName.sort(Comparator.comparing(Emp::dept));      // 부서로 다시 정렬해도 부서 안의 이름 순서는 유지
        System.out.println("④ 이름순 → 부서순(안정) → " + byName);

        // ⑤ equals와 일관되지 않은 compareTo: BigDecimal 1.0 vs 1.00
        List<BigDecimal> money = List.of(new BigDecimal("1.0"), new BigDecimal("1.00"));
        System.out.println("⑤ equals=" + money.get(0).equals(money.get(1)) + ", compareTo=" + money.get(0).compareTo(money.get(1))
                + " → HashSet 크기 " + new HashSet<>(money).size() + ", TreeSet 크기 " + new TreeSet<>(money).size());

        // ⑥ 문자열 순서: 코드 단위 순서 vs 대소문자 무시 vs 로캘(Collator)
        List<String> words = new ArrayList<>(List.of("banana", "Apple", "cherry", "나무", "가방", "Zebra", "éclair"));
        List<String> w1 = new ArrayList<>(words); Collections.sort(w1);
        List<String> w2 = new ArrayList<>(words); w2.sort(String.CASE_INSENSITIVE_ORDER);
        List<String> w3 = new ArrayList<>(words); w3.sort(Collator.getInstance(Locale.ENGLISH));
        System.out.println("⑥ 자연 순서     → " + w1);
        System.out.println("   대소문자 무시 → " + w2);
        System.out.println("   Collator(EN) → " + w3);

        // ⑦ reversed()는 '지금까지의 체인 전체'를 뒤집는다
        List<Emp> r1 = new ArrayList<>(emps), r2 = new ArrayList<>(emps);
        r1.sort(Comparator.comparing(Emp::dept).thenComparing(Emp::name).reversed());
        r2.sort(Comparator.comparing(Emp::dept).thenComparing(Emp::name, Comparator.reverseOrder()));
        System.out.println("⑦ comparing(부서).thenComparing(이름).reversed() → " + r1 + " / 이름만 역순 → " + r2);

        // ⑧ 계약을 어긴 비교자: 같은 값에도 0을 돌려주지 않는다
        List<Integer> data = new ArrayList<>(List.of(1, 4, 1, 0, 4, 4, 4, 2, 2, 4, 0, 2, 1, 0, 2, 2, 3, 3, 0, 0, 1, 0, 1, 4, 2, 1, 1, 3, 3, 3, 0, 3));
        try { data.sort((a, b) -> a < b ? -1 : 1); System.out.println("⑧ 통과"); }
        catch (IllegalArgumentException e) { System.out.println("⑧ (a, b) -> a < b ? -1 : 1 → IllegalArgumentException: " + e.getMessage()); }
    }
}
