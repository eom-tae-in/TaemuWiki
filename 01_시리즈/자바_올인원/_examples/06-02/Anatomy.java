/** Throwable이 담고 있는 네 가지: 종류(클래스), 메시지, 스택 트레이스, 원인 (+ 억제된 예외) */
public class Anatomy {
    static void level3() { throw new IllegalStateException("재고가 음수예요: -3"); }
    static void level2() { level3(); }
    static void level1() {
        try { level2(); }
        catch (IllegalStateException e) { throw new RuntimeException("주문 처리 실패", e); }   // 원인으로 감싸기
    }

    // 스택 트레이스를 채우지 않는 가벼운 예외 (protected 생성자의 마지막 인자)
    static class Lightweight extends RuntimeException {
        Lightweight(String m) { super(m, null, false, false); }   // 억제 기록 끔, 스택 트레이스 끔
    }

    // 스택 트레이스는 "던진 곳"이 아니라 "만든 곳"에서 찍혀요
    static final IllegalStateException PREMADE = make();
    static IllegalStateException make() { return new IllegalStateException("미리 만든 예외"); }
    static void throwPremade() { throw PREMADE; }

    public static void main(String[] args) {
        try { level1(); }
        catch (RuntimeException e) {
            System.out.println("toString()      : " + e);
            System.out.println("getMessage()    : " + e.getMessage());
            System.out.println("getCause()      : " + e.getCause());
            System.out.println("스택 트레이스   : " + java.util.Arrays.stream(e.getStackTrace())
                .filter(f -> f.getClassName().startsWith("Anatomy")).map(f -> f.getMethodName() + ":" + f.getLineNumber()).toList());
            System.out.println("원인의 맨 위    : " + e.getCause().getStackTrace()[0]);
        }

        Exception noMsg = new Exception();
        System.out.println("메시지 없는 예외: toString=" + noMsg + ", getMessage=" + noMsg.getMessage());

        Throwable t = new Exception("바깥");
        t.initCause(new Error("안쪽"));
        try { t.initCause(new Error("또")); }
        catch (IllegalStateException e) { System.out.println("initCause 두 번 → " + e.getMessage()); }
        try { new Exception("나").initCause(null); System.out.println("initCause(null)은 '원인 없음'으로 확정"); }
        catch (Exception e) { System.out.println(e); }

        try { throwPremade(); }
        catch (IllegalStateException e) {
            System.out.println("미리 만든 예외의 맨 위 프레임 → " + e.getStackTrace()[0].getMethodName() + "   (throwPremade가 아님!)");
        }

        var light = new Lightweight("가벼움");
        System.out.println("스택 트레이스 끈 예외: 깊이 = " + light.getStackTrace().length);
        light.addSuppressed(new RuntimeException("무시됨"));
        System.out.println("억제 기록 끈 예외: getSuppressed 개수 = " + light.getSuppressed().length);
    }
}
