public class Quiz {
    static final int A = 10;
    static final Integer B = 20;
    static final String C = "x" + A;
    static final String D = "x" + B;

    public static void main(String[] args) {
        System.out.println((C == "x10") + " " + (D == "x20") + " " + D.equals("x20") + " "
                + Quiz.class.getDeclaredFields().length);
    }
}
