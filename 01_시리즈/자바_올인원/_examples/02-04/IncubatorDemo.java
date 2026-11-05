import jdk.incubator.vector.IntVector;

/**
 * 02-04 실습 2 — Incubator 모듈 맛보기 (Vector API, JDK 25에서 10번째 Incubator)
 * 실행: java --add-modules jdk.incubator.vector IncubatorDemo.java
 */
public class IncubatorDemo {
    public static void main(String[] args) {
        // 이 CPU에서 한 번에 int 몇 개를 같이 계산할 수 있는지 (SIMD 레지스터 크기)
        System.out.println(IntVector.SPECIES_PREFERRED);
    }
}
