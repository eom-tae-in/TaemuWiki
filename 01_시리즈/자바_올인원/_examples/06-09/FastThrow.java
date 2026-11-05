/** 같은 자리에서 NPE가 아주 많이 나면? JIT이 스택 트레이스 없는 예외로 바꿔 던져요 (OmitStackTraceInFastThrow) */
public class FastThrow {
    static int len(String s) { return s.length(); }       // s가 null이면 NPE
    public static void main(String[] args) {
        int withTrace = 0, withoutTrace = 0;
        String firstLost = null;
        for (int i = 0; i < 200_000; i++) {
            try { len(null); }
            catch (NullPointerException e) {
                if (e.getStackTrace().length > 0) withTrace++;
                else { withoutTrace++; if (firstLost == null) firstLost = "반복 " + i + "번째, 메시지=" + e.getMessage(); }
            }
        }
        System.out.println("스택 트레이스 있음: " + withTrace + ", 없음: " + withoutTrace);
        System.out.println("처음 사라진 시점: " + firstLost);
    }
}
