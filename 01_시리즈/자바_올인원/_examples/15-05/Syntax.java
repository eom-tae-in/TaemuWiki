import java.util.*;

/** 15-05 실습 대상 — 문법마다 작은 메서드 하나. SyntaxDemo가 javap로 열어 봐요. */
public class Syntax {
    static int sumArray(int[] a) { int s = 0; for (int x : a) s += x; return s; }
    static int sumList(List<Integer> l) { int s = 0; for (int x : l) s += x; return s; }
    static String dense(int d) { switch (d) { case 1: return "월"; case 2: return "화"; case 3: return "수"; case 4: return "목"; default: return "?"; } }
    static String sparse(int code) { switch (code) { case 200: return "OK"; case 404: return "없음"; case 500: return "오류"; default: return "?"; } }
    static int str(String s) { switch (s) { case "Aa": return 1; case "BB": return 2; case "C": return 3; default: return 0; } }
    enum Color { RED, GREEN, BLUE }
    static int color(Color c) { switch (c) { case RED: return 1; case GREEN: return 2; default: return 3; } }
    static int dow(java.time.DayOfWeek d) { switch (d) { case SATURDAY: return 1; case SUNDAY: return 1; default: return 0; } }
    static int tryFinally(int x) { try { if (x > 0) return work(x); return -1; } finally { cleanup(); } }
    static int work(int x) { return x; }
    static void cleanup() { }
    static int boxing() { Integer a = 127; Integer b = a + 1; return b; }
    static String concat(String n, int age) { return n + "님은 " + age + "살"; }
    static void sync(Object lock) { synchronized (lock) { cleanup(); } }
    static void check(int x) { assert x > 0 : "양수"; }
    record Point(int x, int y) { }
    static String pattern(Object o) {
        return switch (o) { case Integer i when i > 0 -> "양수"; case Integer i -> "정수"; case String s -> "문자열"; default -> "기타"; };
    }
    static Runnable lambda(String msg) { return () -> System.out.println(msg); }
}
