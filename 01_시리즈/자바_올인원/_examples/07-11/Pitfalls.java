import java.util.*;

/** 오토박싱의 함정들 */
public class Pitfalls {
    public static void main(String[] args) {
        // ① Map.get의 null → int로 언박싱
        Map<String, Integer> stock = new HashMap<>(Map.of("사과", 3));
        try {
            int pear = stock.get("배");                       // null.intValue()
            System.out.println(pear);
        } catch (NullPointerException e) {
            System.out.println("① " + e.getMessage());
        }
        System.out.println("   getOrDefault: " + stock.getOrDefault("배", 0));

        // ② List<Integer>.remove(int) vs remove(Object)
        List<Integer> nums = new ArrayList<>(List.of(10, 20, 30, 2));
        nums.remove(2);                                          // 인덱스 2를 지움 → 30이 사라짐
        System.out.println("② remove(2) 뒤: " + nums);
        nums.remove(Integer.valueOf(2));                         // 값 2를 지움
        System.out.println("   remove(Integer.valueOf(2)) 뒤: " + nums);

        // ③ 타입이 다른 래퍼의 equals
        Long id = 1L;
        System.out.println("③ Long(1).equals(1) = " + id.equals(1) + ", Set<Long>.contains(1) = " + Set.of(1L, 2L).contains(1)
                + ", id == 1 → " + (id == 1));

        // ④ 조건 연산자에서 숨은 언박싱 (06-10)
        Integer cached = null;
        try {
            Integer v = true ? cached : 0;                       // Integer와 int → 결과 타입 int → cached.intValue()
            System.out.println(v);
        } catch (NullPointerException e) {
            System.out.println("④ 조건 연산자: NPE (" + e.getMessage() + ")");
        }

        // ⑤ 비교자에서 뺄셈을 쓰면 오버플로
        List<Integer> vals = new ArrayList<>(List.of(5, Integer.MIN_VALUE, -1, Integer.MAX_VALUE, 0));
        vals.sort((x, y) -> x - y);
        System.out.println("⑤ (x, y) -> x - y 정렬: " + vals);
        vals.sort(Integer::compare);
        System.out.println("   Integer::compare 정렬: " + vals);

        // ⑥ Double의 equals는 ==와 달라요
        System.out.println("⑥ 0.0 == -0.0 " + (0.0 == -0.0) + ", Double.valueOf(0.0).equals(-0.0) " + Double.valueOf(0.0).equals(-0.0)
                + ", NaN == NaN " + (Double.NaN == Double.NaN) + ", Double.valueOf(NaN).equals(NaN) " + Double.valueOf(Double.NaN).equals(Double.NaN));
    }
}
