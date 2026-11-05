public class Quiz {
    static int div(int a, int b) { return a / b; }

    public static void main(String[] args) {
        ArithmeticException last = null;
        for (int i = 0; i < 1_000_000; i++) {
            try { div(i, 0); } catch (ArithmeticException e) { last = e; }
        }
        System.out.println(last.getMessage() + " " + last.getStackTrace().length);
    }
}
