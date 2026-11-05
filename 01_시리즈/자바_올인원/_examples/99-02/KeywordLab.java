import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 99-02 키워드·연산자 우선순위 표 실습: javac에게 직접 물어 표를 확인해요.
 * 실행: java -Dstdout.encoding=UTF-8 KeywordLab.java   (약 20초, work/는 끝나면 지워요)
 */
public class KeywordLab {
    static final Path WORK = Path.of("work");
    static int seq;

    static final String[] RESERVED = {"abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private", "protected",
            "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
            "transient", "try", "void", "volatile", "while", "_"};
    static final String[] CONTEXTUAL = {"exports", "module", "non-sealed", "open", "opens", "permits", "provides", "record",
            "requires", "sealed", "to", "transitive", "uses", "var", "when", "with", "yield"};
    static final String[] LITERALS = {"true", "false", "null"};

    public static void main(String[] args) throws Exception {
        deleteWork();
        Files.createDirectories(WORK);
        try {
            keywords();
            precedence();
            order();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① 키워드: 변수 이름·클래스 이름으로 써 보기 ─────────────
    static void keywords() throws Exception {
        System.out.println("① 키워드를 지역 변수 이름으로 써 보기 — javac(JDK 25) 기본, 결과 O = 컴파일됨 · X = 오류 · W = 경고와 함께 됨");
        int okR = 0;
        for (String k : RESERVED) if (compile("class T { void m() { int " + k + " = 1; } }").startsWith("O")) okR++;
        System.out.printf("  예약 키워드 %d개 중 변수 이름으로 컴파일된 것 %d개(`_`만 22부터 '이름 없는 변수'로 가능)%n", RESERVED.length, okR);
        System.out.printf("  `int _ = 1;` → 25: %s · --release 21: %s · --release 8: %s%n",
                compile("class T { void m() { int _ = 1; } }"), compile("class T { void m() { int _ = 1; } }", "--release", "21"),
                compile("class T { void m() { int _ = 1; } }", "--release", "8"));
        System.out.printf("  `int goto = 1;` → %s · `int const = 1;` → %s (쓰이지 않지만 예약)%n",
                compile("class T { void m() { int goto = 1; } }"), compile("class T { void m() { int const = 1; } }"));
        for (String k : LITERALS) System.out.printf("  리터럴 `%s`를 변수 이름으로 → %s%n", k, compile("class T { void m() { int " + k + " = 1; } }"));
        System.out.println("  문맥 키워드(contextual): 변수 이름 / 클래스 이름 / 메서드 이름 — JDK 25 기본");
        StringBuilder line = new StringBuilder("   ");
        for (String k : CONTEXTUAL) {
            String v = compile("class T { void m() { int " + k + " = 1; } }").substring(0, 1);
            String c = compile("class " + k + " {}").substring(0, 1);
            String me = compile("class T { void " + k + "() {} }").substring(0, 1);
            line.append(String.format(" %s %s/%s/%s ·", k, v, c, me));
            if (line.length() > 100) { System.out.println(line); line = new StringBuilder("   "); }
        }
        if (line.length() > 3) System.out.println(line);
        System.out.printf("  `class var {}` 오류 메시지: %s%n", compile("class var {}"));
        System.out.printf("  `class yield {}` → 25: %s · --release 13: %s%n", compile("class yield {}"), compile("class yield {}", "--release", "13"));
        System.out.printf("  `class record {}` → 25: %s · --release 15: %s%n", compile("class record {}"), compile("class record {}", "--release", "15"));
    }

    // ───────────── ② 우선순위: 결과로 확인 ─────────────
    static int f(StringBuilder log, int v) { log.append(v); return v; }

    static void precedence() throws Exception {
        System.out.println("② 우선순위 — 괄호 없는 식의 결과");
        int i = 5;
        int a = 1, b = 2, c = 3;
        String[] rows = {
                "1 + 2 * 3 = " + (1 + 2 * 3),
                "(1 + 2) * 3 = " + ((1 + 2) * 3),
                "10 - 4 - 3 = " + (10 - 4 - 3) + " (왼쪽부터)",
                "1 << 2 + 1 = " + (1 << 2 + 1) + " (+가 <<보다 먼저)",
                "-5 >> 1 = " + (-5 >> 1) + " · -5 >>> 28 = " + (-5 >>> 28),
                "(int) 3.7 * 2 = " + ((int) 3.7 * 2) + " · (int) (3.7 * 2) = " + (int) (3.7 * 2),
                "true || false && false = " + (true || false && false) + " (&&가 ||보다 먼저)",
                "6 & 3 ^ 1 | 8 = " + (6 & 3 ^ 1 | 8) + " (& → ^ → | 순)",
                "\"\" + 1 + 2 = " + ("" + 1 + 2) + " · 1 + 2 + \"\" = " + (1 + 2 + ""),
                "a < b == b < c = " + (a < b == b < c) + " (관계 연산이 ==보다 먼저)",
                "true ? 1 : false ? 2 : 3 = " + (true ? 1 : false ? 2 : 3) + " (삼항은 오른쪽으로 묶임)",
                "i++ + ++i (i=5) = " + (i++ + ++i) + " · 끝난 뒤 i = " + i,
                "a = b = c → a = " + (a = b = c) + " (대입은 오른쪽부터)",
                "-2 * -3 = " + (-2 * -3) + " · - -5 = " + (- -5) + " · ~5 = " + (~5) + " · !true = " + (!true),
        };
        for (String r : rows) System.out.println("  " + r);
        System.out.println("  컴파일되지 않는 식:");
        for (String expr : new String[]{"5 & 3 == 3", "1 < 2 < 3", "!5", "x = 1 + = 2"}) {
            String src = "class T { void m() { int x = 0; var r = " + expr + "; } }";
            System.out.printf("    %-12s → %s%n", expr, compile(src));
        }
        byte by = 10;
        by += 300;                       // 복합 대입은 몰래 (byte)로 되돌려요
        char ch = 'a';
        int n = 0;
        System.out.printf("  복합 대입: byte by = 10; by += 300 → %d · by = by + 300 → %s%n", by, compile("class T { void m() { byte by = 10; by = by + 300; } }"));
        System.out.printf("  삼항의 타입: true ? 'x' : 0 → %s · false ? 'x' : n(int 변수) → %s · true ? 1 : 2.0 → %s%n",
                (true ? 'x' : 0), (false ? 'x' : n), (true ? 1 : 2.0));
        if (ch == 'z') System.out.print("");
    }

    // ───────────── ③ 우선순위 ≠ 평가 순서 ─────────────
    static void order() {
        System.out.println("③ 우선순위는 '어떻게 묶나', 평가 순서는 '무엇부터 계산하나'(JLS §15.7: 피연산자는 왼쪽부터)");
        StringBuilder log = new StringBuilder();
        int r = f(log, 1) + f(log, 2) * f(log, 3);
        System.out.println("  f(1) + f(2) * f(3) = " + r + " · 부른 순서 " + log);
        int[] arr = new int[3];
        int i = 0;
        arr[i] = i = 2;
        System.out.println("  int i = 0; arr[i] = i = 2; → arr = " + java.util.Arrays.toString(arr) + " · i = " + i + " (왼쪽의 arr[i]를 먼저 정함)");
        int k = 1;
        k = k++ + k;
        System.out.println("  int k = 1; k = k++ + k; → k = " + k + " (k++는 1을 내고 k를 2로, 그다음 + k는 2)");
        log.setLength(0);
        boolean sc = f(log, 0) == 1 && f(log, 9) == 9;
        System.out.println("  f(0) == 1 && f(9) == 9 → " + sc + " · 부른 순서 " + log + " (&&는 왼쪽이 거짓이면 오른쪽을 안 계산)");
    }

    // ───────────── 컴파일 도구 ─────────────
    static String compile(String src, String... opts) throws IOException {
        Path dir = WORK.resolve("k" + (seq++));
        Files.createDirectories(dir);
        Path f = dir.resolve(src.startsWith("class T ") ? "T.java" : nameOf(src) + ".java");
        Files.writeString(f, src);
        List<String> a = new ArrayList<>(List.of(opts));
        a.addAll(List.of("-Xlint:all", "-d", dir.toString(), f.toString()));
        StringWriter sw = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), a.toArray(String[]::new));
        String out = sw.toString();
        if (rc == 0) {
            Matcher w = Pattern.compile("warning: (?:\\[[a-z-]+\\] )?([^\\n]+)").matcher(out);
            List<String> ws = new ArrayList<>();
            while (w.find()) if (!w.group(1).contains("bootstrap class path") && !w.group(1).contains("obsolete") && !w.group(1).contains("-Xlint:-options")) ws.add(w.group(1));
            return ws.isEmpty() ? "O" : "W(" + ws.get(0) + ")";
        }
        Matcher e = Pattern.compile("error: ([^\\n]+)").matcher(out);
        return e.find() ? "X(" + e.group(1) + ")" : "X";
    }

    static String nameOf(String src) {
        Matcher m = Pattern.compile("class (\\S+)").matcher(src);
        return m.find() ? (m.group(1).equals("_") ? "U" : m.group(1).replace("-", "")) : "T";
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
