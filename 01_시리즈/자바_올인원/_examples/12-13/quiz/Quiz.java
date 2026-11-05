/** 12-13 퀴즈 2 확인: redirectErrorStream과 종료 코드 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Process p = new ProcessBuilder("sh", "-c", "echo out; echo err >&2; exit 7")
                .redirectErrorStream(true).start();
        String s = new String(p.getInputStream().readAllBytes()).replace("\n", "/");
        System.out.println(s + " " + p.waitFor() + " " + p.getErrorStream().read());
    }
}
