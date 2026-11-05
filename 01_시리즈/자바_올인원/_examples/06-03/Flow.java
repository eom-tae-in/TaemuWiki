/** try-catch-finally의 실행 순서를 로그로 찍어 보기 */
public class Flow {
    static StringBuilder log = new StringBuilder();
    static void step(String s) { log.append(s).append(' '); }

    static void run(String label, int mode) {
        log.setLength(0);
        try {
            step("try시작");
            if (mode == 1) throw new IllegalStateException("잡히는 예외");
            if (mode == 2) throw new UnsupportedOperationException("안 잡히는 예외");
            step("try끝");
        } catch (IllegalStateException e) {
            step("catch");
        } finally {
            step("finally");
        }
        step("다음줄");
        System.out.printf("%-14s %s%n", label, log);
    }

    static String withReturn() {
        log.setLength(0);
        try {
            step("try");
            return "try의 return";
        } finally {
            step("finally");                // return 값이 정해진 "뒤", 메서드를 떠나기 "전"
        }
    }

    public static void main(String[] args) {
        run("① 정상", 0);
        run("② 잡힘", 1);
        try { run("③ 안 잡힘", 2); }
        catch (UnsupportedOperationException e) { System.out.printf("%-14s %s → 예외는 밖으로: %s%n", "③ 안 잡힘", log, e.getMessage()); }
        String r = withReturn();
        System.out.printf("%-14s %s → 결과 = %s%n", "④ return", log, r);
    }
}
