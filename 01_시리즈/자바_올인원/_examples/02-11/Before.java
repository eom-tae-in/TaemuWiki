// 02-11 실습 — 이름과 모양만 나쁜 코드 (동작은 After.java와 똑같아요)
public class Before {
    static final int max = 10;
    static int calc(int[] a, int f) {
        int t = 0;
        for (int i = 0; i < a.length; i++) { if (a[i] > 0) t += a[i]; }
        if (f == 1) t = t * (100 - max) / 100;
        return t;
    }
    public static void main(String[] args) {
        System.out.println(calc(new int[] {12000, -500, 8000}, 1));
    }
}
