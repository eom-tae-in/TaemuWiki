/** StackOverflowError의 스택 트레이스는 몇 줄일까? (기본 최대 1024 프레임) */
public class DeepTrace {
    static int depth = 0;
    static void dive() { depth++; dive(); }
    public static void main(String[] args) {
        try { dive(); }
        catch (StackOverflowError e) {
            System.out.println("실제 깊이 약 " + depth + ", 스택 트레이스에 남은 프레임 " + e.getStackTrace().length + "개");
        }
    }
}
