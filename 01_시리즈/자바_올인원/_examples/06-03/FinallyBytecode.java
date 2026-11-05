/** finally는 바이트코드에서 "복사"돼요: 빠져나가는 길마다 한 벌씩 */
public class FinallyBytecode {
    static void work() {}
    static void cleanup() {}
    static int f(boolean b) {
        try {
            if (b) return 1;          // 길 ① return
            work();
            return 2;                 // 길 ② return
        } catch (IllegalStateException e) {
            return 3;                 // 길 ③ catch 안의 return
        } finally {
            cleanup();                // 길 ④ 예상 못 한 예외(any)까지 → 4벌
        }
    }
    public static void main(String[] args) { System.out.println(f(true) + " " + f(false)); }
}
