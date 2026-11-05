import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import java.util.zip.*;
import javax.tools.ToolProvider;

/**
 * 24-02 시큐어 코딩 기본 — 실습 (모든 것은 이 폴더의 work/ 안에서만 일어나고 끝나면 지워요)
 *   ① 경로 조작   ② 압축 해제 경로(Zip Slip)   ③ 명령 주입(무해한 echo로)   ④ 정규식 폭주(ReDoS)
 *   ⑤ 비밀 정보: 힙 덤프에 남는 String vs 지운 char[] · record toString · 클래스 파일 속 하드코딩   ⑥ 크기 검사의 정수 넘침
 * 실행: java -Dstdout.encoding=UTF-8 SecureLab.java
 */
public class SecureLab {
    static final Path WORK = Path.of("work").toAbsolutePath();

    public static void main(String[] args) throws Exception {
        try {
            Files.createDirectories(WORK);
            pathTraversal();
            zipSlip();
            commandInjection();
            redos();
            secrets();
            overflow();
        } finally {
            try (var s = Files.walk(WORK)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    // ① ------------------------------------------------------------------
    static void pathTraversal() throws Exception {
        System.out.println("① 경로 조작 — 업로드 폴더 work/uploads 안의 파일만 내려받게 하려면");
        Path base = WORK.resolve("uploads");
        Files.createDirectories(base.resolve("sub"));
        Files.writeString(base.resolve("report.txt"), "공개 보고서");
        Files.writeString(WORK.resolve("secret.txt"), "서버 비밀");
        Files.createSymbolicLink(base.resolve("link.txt"), WORK.resolve("secret.txt"));       // 누군가 업로드 폴더에 심어 둔 심볼릭 링크
        for (String input : List.of("report.txt", "../secret.txt", "sub/../../secret.txt", WORK.resolve("secret.txt").toString(), "..%2Fsecret.txt", "link.txt")) {
            String naive = read(base.resolve(input));
            Path normalized = base.resolve(input).normalize();
            String check1 = normalized.startsWith(base) ? read(normalized) : "거부";
            String check2;
            try { Path real = normalized.toRealPath(); check2 = real.startsWith(base.toRealPath()) ? read(real) : "거부"; }
            catch (IOException e) { check2 = "없음"; }
            System.out.printf("  입력 %-28s | 그냥 resolve: %-10s | normalize+startsWith: %-10s | toRealPath+startsWith: %s%n", "\"" + rel(input) + "\"", naive, check1, check2);
        }
    }

    static String rel(String s) { return s.replace(WORK.toString(), "/…/work"); }
    static String read(Path p) { try { return Files.readString(p); } catch (IOException e) { return "없음"; } }

    // ② ------------------------------------------------------------------
    static void zipSlip() throws Exception {
        System.out.println("\n② 압축 해제 — 항목 이름에 ../ 가 든 zip (work/extract 에 풀기)");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(bytes)) {
            for (String name : List.of("docs/readme.txt", "../escaped.txt")) { z.putNextEntry(new ZipEntry(name)); z.write(("내용: " + name).getBytes(StandardCharsets.UTF_8)); z.closeEntry(); }
        }
        for (boolean safe : new boolean[] { false, true }) {
            Path dest = WORK.resolve("extract");
            Files.createDirectories(dest);
            Files.deleteIfExists(WORK.resolve("escaped.txt"));
            List<String> log = new ArrayList<>();
            try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                    Path target = dest.resolve(e.getName()).normalize();
                    if (safe && !target.startsWith(dest)) { log.add(e.getName() + " → 거부"); continue; }
                    Files.createDirectories(target.getParent());
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    log.add(e.getName() + " → " + WORK.relativize(target));
                }
            }
            System.out.printf("  %s %s | work/escaped.txt 생김? %s%n", safe ? "검사함:  " : "검사 없음:", log, Files.exists(WORK.resolve("escaped.txt")));
        }
    }

    // ③ ------------------------------------------------------------------
    static void commandInjection() throws Exception {
        System.out.println("\n③ 명령 주입 — 사용자가 준 이름을 echo로 출력하는 기능 (무해한 echo만 써요)");
        String input = "kim; echo INJECTED";
        System.out.println("  입력: \"" + input + "\"");
        System.out.println("  셸 문자열로 이어 붙이기 sh -c \"echo hello \" + 입력 → " + run(new ProcessBuilder("sh", "-c", "echo hello " + input)));
        System.out.println("  인자 목록으로 넘기기 ProcessBuilder(\"echo\", \"hello\", 입력) → " + run(new ProcessBuilder("echo", "hello", input)));
    }

    static String run(ProcessBuilder pb) throws Exception {
        Process p = pb.redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip().replace("\n", " ⏎ ");
        p.waitFor();
        return "[" + out + "]";
    }

    // ④ ------------------------------------------------------------------
    static void redos() throws Exception {
        System.out.println("\n④ 정규식 폭주 — \"a\" n개 뒤에 \"!\"가 붙은 입력(어느 정규식도 일치하지 않음)");
        Pattern nested = Pattern.compile("(a+)+$"), backref = Pattern.compile("(a+)+\\1$"), possessive = Pattern.compile("(a++)+\\1$");
        for (int n : new int[] { 16, 18, 20, 22, 24 }) {
            String s = "a".repeat(n) + "!";
            System.out.printf("  n=%2d  (a+)+$ %5.2f ms | (a+)+\\1$ %7.1f ms | (a++)+\\1$ %5.2f ms%n", n, time(nested, s), time(backref, s), time(possessive, s));
        }
        String s = "a".repeat(30) + "!";
        long t = System.nanoTime();
        try { backref.matcher(new Deadline(s, System.nanoTime() + 100_000_000L)).find(); System.out.println("  끝남"); }
        catch (IllegalStateException e) { System.out.printf("  n=30을 100ms 시간 한도로 감싸면 → %s, 약 %d ms에 중단%n", e.getMessage(), Math.round((System.nanoTime() - t) / 1e6 / 10) * 10); }
    }

    static double time(Pattern p, String s) { long t = System.nanoTime(); p.matcher(s).find(); return (System.nanoTime() - t) / 1e6; }

    /** 정규식 엔진은 인터럽트를 보지 않아서, 글자를 읽을 때마다 시간을 확인하는 CharSequence로 감싸 한도를 걸어요. */
    record Deadline(CharSequence s, long deadlineNanos) implements CharSequence {
        public char charAt(int i) { if (System.nanoTime() > deadlineNanos) throw new IllegalStateException("정규식 시간 초과"); return s.charAt(i); }
        public int length() { return s.length(); }
        public CharSequence subSequence(int a, int b) { return new Deadline(s.subSequence(a, b), deadlineNanos); }
        public String toString() { return s.toString(); }
    }

    // ⑤ ------------------------------------------------------------------
    static void secrets() throws Exception {
        System.out.println("\n⑤ 비밀 정보");
        char[] typedA = makeSecret('A'), typedB = makeSecret('B');                      // 로그인 폼에서 받은 암호 두 개(코드에 글자로 없음)
        String asString = new String(typedA);                                           // 흔한 방식: String으로 받아서 씀
        Arrays.fill(typedA, '\0');
        boolean ok = check(asString);
        asString = null;                                                                 // 참조를 버려도 GC 전까진 힙에 남아요
        boolean ok2 = check(new String(typedB, 0, 0)) || checkChars(typedB);
        Arrays.fill(typedB, '\0');                                                       // char[]는 다 쓰자마자 0으로 지울 수 있어요
        Path dump = WORK.resolve("heap.hprof");
        ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(dump.toString(), false);   // 죽은 객체까지
        byte[] heap = Files.readAllBytes(dump);
        String a = new String(makeSecret('A')), b = new String(makeSecret('B'));
        System.out.printf("  힙 덤프(%d MB)에서 찾은 횟수: String으로 다룬 암호 %d번 | 다 쓰고 0으로 지운 char[] 암호 %d번  (검사 결과 %s/%s)%n",
                heap.length / (1024 * 1024), count(heap, a.getBytes(StandardCharsets.ISO_8859_1)) + count(heap, a.getBytes(StandardCharsets.UTF_16BE)),
                count(heap, b.getBytes(StandardCharsets.UTF_16BE)) + count(heap, b.getBytes(StandardCharsets.ISO_8859_1)), ok, ok2);

        record Login(String user, String password) { }
        record SafeLogin(String user, String password) { @Override public String toString() { return "SafeLogin[user=" + user + ", password=***]"; } }
        System.out.println("  로그에 객체를 찍으면: " + new Login("kim", "hunter2") + " | toString을 가린 것: " + new SafeLogin("kim", "hunter2"));

        Path src = WORK.resolve("src/Config.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, "public class Config { static final String API_KEY = \"sk-demo-0123456789abcdef\"; static String key() { return API_KEY; } }");
        ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", WORK.resolve("classes").toString(), src.toString());
        byte[] cls = Files.readAllBytes(WORK.resolve("classes/Config.class"));
        System.out.println("  소스에 박은 키는 .class(" + cls.length + "바이트)에도 그대로: 'sk-demo-0123456789abcdef' 찾은 횟수 " + count(cls, "sk-demo-0123456789abcdef".getBytes(StandardCharsets.UTF_8)));
    }

    static char[] makeSecret(char tag) { char[] c = new char[20]; for (int i = 0; i < c.length; i++) c[i] = (char) ('a' + (i * 7 + tag) % 26); c[0] = tag; return c; }
    static boolean check(String pw) { return pw.length() == 20; }
    static boolean checkChars(char[] pw) { return pw.length == 20; }

    static int count(byte[] hay, byte[] needle) {
        int n = 0;
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            n++;
        }
        return n;
    }

    // ⑥ ------------------------------------------------------------------
    static void overflow() {
        System.out.println("\n⑥ 크기 검사의 정수 넘침 — 버퍼 길이 100, offset 10, 요청 len = Integer.MAX_VALUE");
        int length = 100, offset = 10, len = Integer.MAX_VALUE;
        System.out.println("  if (offset + len > length) 거부  → offset + len = " + (offset + len) + " → " + (offset + len > length ? "거부" : "통과!"));
        System.out.println("  if (len > length - offset) 거부  → " + (len > length - offset ? "거부" : "통과"));
        try { Math.addExact(offset, len); } catch (ArithmeticException e) { System.out.println("  Math.addExact(offset, len) → ArithmeticException: " + e.getMessage()); }
        System.out.println("  Objects.checkFromIndexSize(offset, len, length) → " + tryCheck(() -> Objects.checkFromIndexSize(offset, len, length)));
    }

    static String tryCheck(Runnable r) { try { r.run(); return "통과"; } catch (IndexOutOfBoundsException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); } }
}
