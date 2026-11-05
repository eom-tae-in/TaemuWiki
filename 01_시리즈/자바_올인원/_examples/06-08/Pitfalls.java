/** 사용자 정의 예외의 함정: 원인 순환, 직렬화, 무거운 필드 */
public class Pitfalls {
    public static void main(String[] args) {
        // ① 자기 자신을 원인으로? → 금지
        Exception self = new Exception("나");
        try { self.initCause(self); }
        catch (IllegalArgumentException e) { System.out.println("① " + e.getMessage()); }

        // ② 두 예외가 서로를 원인으로 (순환) → 만들 수는 있고, 출력은 순환을 감지해요
        Exception a = new Exception("A"), b = new Exception("B");
        a.initCause(b);
        b.initCause(a);
        java.io.StringWriter sw = new java.io.StringWriter();
        a.printStackTrace(new java.io.PrintWriter(sw));
        sw.toString().lines().filter(l -> l.contains("Caused by") || l.contains("CIRCULAR")).forEach(l -> System.out.println("② " + l.strip()));
    }
}
