/** Error도 잡을 "수는" 있어요. 하지만 잡은 뒤에 무엇을 믿을 수 있을까? */
public class CatchErrors {
    static int depth = 0;
    static void dive() { depth++; dive(); }

    public static void main(String[] args) {
        try { dive(); }
        catch (StackOverflowError e) { System.out.println("StackOverflowError 잡음: 깊이 약 " + depth + " 에서"); }

        try {
            long[] huge = new long[Integer.MAX_VALUE - 8];        // 약 16GB 요청
            System.out.println(huge.length);
        } catch (OutOfMemoryError e) {
            System.out.println("OutOfMemoryError 잡음: " + e.getMessage());
        }
        System.out.println("프로그램은 계속 돌아요 — 하지만 이 상태를 믿어도 될까요?");
    }
}
