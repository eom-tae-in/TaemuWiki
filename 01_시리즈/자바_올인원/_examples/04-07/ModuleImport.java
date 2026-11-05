/** 04-07 실습 — 모듈 import 선언 (JDK 25 정식, JEP 511): java ModuleImport.java */
import module java.base;        // java.base가 내보내는 모든 패키지 (25)
public class ModuleImport {
    public static void main(String[] a) {
        List<String> xs = List.of("b", "a");
        Map<String, Integer> m = new HashMap<>();
        Path p = Path.of("x.txt");
        System.out.println(xs.stream().sorted().toList() + " " + m + " " + p + " " + LocalDate.of(2025, 9, 16));
    }
}
