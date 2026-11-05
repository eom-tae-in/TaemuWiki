/**
 * 03-14 실습 — 자바는 항상 값으로 전달한다
 *   java PassByValue.java
 */
import java.util.*;

public class PassByValue {
    static class Box { int v; Box(int v) { this.v = v; } public String toString() { return "Box(" + v + ")"; } }

    static void addOne(int x)          { x = x + 1; }                 // 기본형: 값의 복사본
    static void fill(Box b)            { b.v = 99; }                  // 위치표 복사본으로 객체 안을 바꿈
    static void replace(Box b)         { b = new Box(7); b.v = 8; }  // 복사본에 새 위치를 넣을 뿐
    static void swap(Box a, Box b)     { Box t = a; a = b; b = t; }  // 복사본끼리 바꿀 뿐
    static void shout(String s)        { s = s + "!"; }               // String은 불변 + 새 객체를 복사본에
    static void shout(StringBuilder s) { s.append("!"); }             // 객체 안을 바꿈
    static void inc(Integer i)         { i++; }                       // i = Integer.valueOf(i + 1) → 새 객체
    static void clear(List<String> l)  { l = new ArrayList<>(); }     // 호출한 쪽 리스트는 그대로
    static void clearReally(List<String> l) { l.clear(); }            // 객체 안을 비움
    static void swapInArray(int[] arr, int i, int j) { int t = arr[i]; arr[i] = arr[j]; arr[j] = t; }

    public static void main(String[] args) {
        int n = 10;
        addOne(n);
        System.out.println("① addOne(n) 후 n = " + n);

        Box box = new Box(10);
        fill(box);
        System.out.println("② fill(box) 후 box = " + box);

        replace(box);
        System.out.println("③ replace(box) 후 box = " + box);

        Box p = new Box(1), q = new Box(2);
        swap(p, q);
        System.out.println("④ swap(p, q) 후 p = " + p + ", q = " + q);

        String s = "hello";
        shout(s);
        StringBuilder sb = new StringBuilder("hello");
        shout(sb);
        System.out.println("⑤ String: " + s + ", StringBuilder: " + sb);

        Integer i = 5;
        inc(i);
        System.out.println("⑥ inc(Integer 5) 후 = " + i);

        List<String> list = new ArrayList<>(List.of("a", "b"));
        clear(list);
        System.out.println("⑦ clear(list) 후 = " + list);
        clearReally(list);
        System.out.println("   clearReally(list) 후 = " + list);

        int[] arr = {1, 2};
        swapInArray(arr, 0, 1);
        System.out.println("⑧ 배열 안에서 swap = " + Arrays.toString(arr));

        // 같은 객체인가? identityHashCode로 확인
        Box shared = new Box(0);
        System.out.println("⑨ main의 shared 식별값 = " + System.identityHashCode(shared));
        peek(shared);
    }
    static void peek(Box b) {
        System.out.println("   peek의 b 식별값     = " + System.identityHashCode(b) + "  ← 같은 객체");
    }
}
