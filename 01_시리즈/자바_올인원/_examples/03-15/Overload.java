/**
 * 03-15 실습 — 오버로딩 해석 3단계와 가변 인자
 *   java Overload.java
 */
import java.util.*;

public class Overload {
    // 1단계(넓히기) vs 2단계(박싱)
    static String a(long x)    { return "a(long)"; }
    static String a(Integer x) { return "a(Integer)"; }
    // 2단계(박싱) vs 3단계(가변 인자)
    static String b(Object x)  { return "b(Object)"; }
    static String b(int... x)  { return "b(int...)"; }
    // 가장 구체적인 것
    static String c(Object x)  { return "c(Object)"; }
    static String c(String x)  { return "c(String)"; }
    // 정적 타입으로 고른다
    static String d(Object x)  { return "d(Object)"; }
    static String d(String x)  { return "d(String)"; }
    // char는?
    static String e(int x)     { return "e(int)"; }
    static String e(double x)  { return "e(double)"; }

    static int sum(int... nums) {                 // nums는 int[]
        int t = 0;
        for (int n : nums) t += n;
        return t;
    }
    static String count(Object... args) { return args == null ? "args == null" : "args.length = " + args.length; }

    public static void main(String[] args) {
        System.out.println("a(5)      → " + a(5) + "     ← 박싱보다 넓히기가 먼저");
        System.out.println("b(5)      → " + b(5) + "    ← 가변 인자보다 박싱이 먼저");
        System.out.println("c(null)   → " + c(null) + "    ← 더 구체적인 String");
        Object o = "문자열";
        System.out.println("d(o)      → " + d(o) + "    ← 실제 객체가 아니라 변수의 타입(Object)으로");
        System.out.println("e('A')    → " + e('A') + "       ← char → int 넓히기가 가장 가까움");

        System.out.println("sum()           = " + sum());
        System.out.println("sum(1, 2, 3)    = " + sum(1, 2, 3));
        System.out.println("sum(new int[]{4, 5}) = " + sum(new int[]{4, 5}));
        System.out.println("count(\"a\", \"b\")              → " + count("a", "b"));
        System.out.println("count(new String[]{\"a\",\"b\"}) → " + count(new String[]{"a", "b"}) + "  ← 배열이 그대로 인자 목록이 됨");
        System.out.println("count((Object) new String[]{\"a\",\"b\"}) → " + count((Object) new String[]{"a", "b"}));
        System.out.println("count((Object[]) null)        → " + count((Object[]) null));

        // List.remove(int) vs remove(Object)
        List<Integer> list = new ArrayList<>(List.of(10, 20, 30, 1));
        list.remove(1);                            // 인덱스 1을 지움(값 1이 아니라!)
        System.out.println("remove(1) 후 → " + list);
        list.remove(Integer.valueOf(1));           // 값 1을 지움
        System.out.println("remove(Integer.valueOf(1)) 후 → " + list);
    }
}
