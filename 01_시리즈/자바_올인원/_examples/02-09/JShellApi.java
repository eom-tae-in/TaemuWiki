/**
 * 02-09 🔬 — JShell은 "도구"이기 전에 "라이브러리(jdk.jshell)"예요.
 *   java JShellApi.java
 */
import jdk.jshell.JShell;
import jdk.jshell.SnippetEvent;

public class JShellApi {
    public static void main(String[] args) {
        try (JShell shell = JShell.create()) {
            for (String code : new String[] { "int x = 20;", "x * 2 + 2", "x / 0" }) {
                for (SnippetEvent e : shell.eval(code)) {
                    System.out.printf("%-12s → 상태=%s, 값=%s, 예외=%s%n",
                            code, e.status(), e.value(),
                            e.exception() == null ? "없음" : e.exception().getClass().getSimpleName());
                }
            }
        }
    }
}
