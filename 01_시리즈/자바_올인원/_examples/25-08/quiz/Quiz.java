public class Quiz {
    static int calls = 0;

    static boolean heavy() {
        calls++;
        return true;
    }

    static int before(int x) {
        if (x > 10 && heavy()) return 1;
        return 0;
    }

    static int after(int x) {          // "변수 추출" 리팩터링을 한 버전
        boolean h = heavy();
        if (x > 10 && h) return 1;
        return 0;
    }

    static int i;

    static int tempBefore() {
        int t = i++;
        return t + t;
    }

    static int tempAfter() {           // "임시 변수 인라인" 리팩터링을 한 버전
        return i++ + i++;
    }

    public static void main(String[] args) {
        int r1 = before(5) + before(20);
        int c1 = calls;
        calls = 0;
        int r2 = after(5) + after(20);
        System.out.println(r1 + " " + c1 + " / " + r2 + " " + calls);

        i = 5;
        int a = tempBefore();
        int ia = i;
        i = 5;
        int b = tempAfter();
        System.out.println(a + " " + ia + " / " + b + " " + i);

        int qty = 10, num = 3, den = 4;
        System.out.println(qty * num / den + " " + qty * (num / den));
    }
}
