import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

/**
 * 12-03 문자 스트림과 인코딩 실습 ①~⑦
 * ④는 locales.sh로 환경을 바꿔 가며 돌려 보세요.
 */
public class CharDemo {
    static final Charset UTF8 = StandardCharsets.UTF_8;

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("data"));
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) chunkBoundary();
        if (only.isEmpty() || only.contains("2")) malformed();
        if (only.isEmpty() || only.contains("3")) unmappable();
        if (only.isEmpty() || only.contains("4")) defaults();
        if (only.isEmpty() || only.contains("5")) bom();
        if (only.isEmpty() || only.contains("6")) readerSpeed();
        if (only.isEmpty() || only.contains("7")) codeUnits();
    }

    /** 한 번에 최대 max바이트만 주는 입력(네트워크처럼 잘게 도착) */
    static InputStream trickle(byte[] data, int max) {
        return new InputStream() {
            int pos;
            @Override public int read() { return pos < data.length ? data[pos++] & 0xFF : -1; }
            @Override public int read(byte[] b, int off, int len) {
                if (pos >= data.length) return -1;
                int n = Math.min(Math.min(len, max), data.length - pos);
                System.arraycopy(data, pos, b, off, n);
                pos += n;
                return n;
            }
        };
    }

    // ① 바이트 덩어리 경계가 글자 한가운데를 자르면?
    static void chunkBoundary() throws IOException {
        String text = "한글 Java 😀";
        byte[] bytes = text.getBytes(UTF8);
        StringBuilder naive = new StringBuilder();
        try (InputStream in = trickle(bytes, 2)) {                 // 2바이트씩 도착
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) != -1) naive.append(new String(buf, 0, n, UTF8));   // 덩어리마다 문자열로
        }
        String viaReader;
        try (Reader r = new InputStreamReader(trickle(bytes, 2), UTF8)) { viaReader = readAll(r); }
        System.out.println("① 원문 \"" + text + "\" (" + bytes.length + "바이트)를 2바이트씩 받아서");
        System.out.println("   덩어리마다 new String → \"" + naive + "\" (대체 문자 " + naive.chars().filter(c -> c == 0xFFFD).count() + "개)");
        System.out.println("   InputStreamReader      → \"" + viaReader + "\" (같음 " + viaReader.equals(text) + ")");
    }

    static String readAll(Reader r) throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] cb = new char[64]; int n;
        while ((n = r.read(cb)) != -1) sb.append(cb, 0, n);
        return sb.toString();
    }

    // ② 규칙에 맞지 않는 바이트(0xFF)를 만나면 API마다 반응이 달라요
    static void malformed() throws Exception {
        byte[] bad = {(byte) 0xEA, (byte) 0xB0, (byte) 0x80, (byte) 0xFF, (byte) 0xEB, (byte) 0x82, (byte) 0x98};   // 가 FF 나
        Path p = Path.of("data/bad.txt");
        Files.write(p, bad);
        Map<String, String> out = new LinkedHashMap<>();
        out.put("new String(bytes, UTF_8)", show(new String(bad, UTF8)));
        out.put("InputStreamReader", tryRead(() -> readAll(new InputStreamReader(new FileInputStream(p.toFile()), UTF8))));
        out.put("FileReader(file, UTF_8)", tryRead(() -> readAll(new FileReader(p.toFile(), UTF8))));
        out.put("Files.readString", tryRead(() -> Files.readString(p)));
        out.put("Files.readAllLines", tryRead(() -> String.join("|", Files.readAllLines(p))));
        out.put("Files.newBufferedReader", tryRead(() -> { try (BufferedReader br = Files.newBufferedReader(p)) { return br.readLine(); } }));
        out.put("Files.lines", tryRead(() -> { try (var s = Files.lines(p)) { return String.join("|", s.toList()); } }));
        out.put("CharsetDecoder(REPORT)", tryRead(() -> UTF8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bad)).toString()));
        System.out.println("② 바이트 [EA B0 80 | FF | EB 82 98] (= 가, 틀린 바이트, 나)를 읽으면:");
        out.forEach((k, v) -> System.out.printf("   %-26s → %s%n", k, v));
    }

    interface IoSupplier { String get() throws Exception; }

    static String tryRead(IoSupplier s) {
        try { return show(s.get()); }
        catch (Exception e) {
            Throwable c = e instanceof UncheckedIOException u ? u.getCause() : e;
            return (c == e ? "" : e.getClass().getSimpleName() + " ← ") + c.getClass().getSimpleName() + ": " + c.getMessage();
        }
    }

    static String show(String s) { return "\"" + s + "\"" + (s.indexOf('�') >= 0 ? " (U+FFFD로 바꿈)" : ""); }

    // ③ 반대 방향: 그 인코딩에 없는 글자를 쓰면?
    static void unmappable() throws Exception {
        String s = "한A😀é";
        Charset latin1 = StandardCharsets.ISO_8859_1;
        byte[] viaGetBytes = s.getBytes(latin1);
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        try (Writer w = new OutputStreamWriter(bout, latin1)) { w.write(s); }
        String files;
        try { Files.writeString(Path.of("data/latin1.txt"), s, latin1); files = "썼음"; }
        catch (IOException e) { files = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        System.out.println("③ \"" + s + "\"를 ISO-8859-1로: getBytes → " + hex(viaGetBytes) + " (\"" + new String(viaGetBytes, latin1) + "\") · OutputStreamWriter → "
                + hex(bout.toByteArray()) + "\n   Files.writeString → " + files);
    }

    // ④ 기본값들 — 무엇이 어디에 쓰이나
    static void defaults() throws Exception {
        System.out.println("④ defaultCharset=" + Charset.defaultCharset() + " · file.encoding=" + System.getProperty("file.encoding")
                + " · native.encoding=" + System.getProperty("native.encoding") + " · stdout.encoding=" + System.getProperty("stdout.encoding")
                + " · sun.jnu.encoding=" + System.getProperty("sun.jnu.encoding"));
        Path w = Path.of("data/default.txt");
        try (Writer fw = new FileWriter(w.toFile())) { fw.write("한글"); }           // 인코딩 생략 → 기본값
        String pathResult;
        try { Path k = Path.of("data/한글.txt"); Files.writeString(k, "x"); pathResult = "만들어짐"; Files.delete(k); }
        catch (InvalidPathException e) { pathResult = "InvalidPathException: " + e.getMessage(); }
        System.out.println("   new FileWriter로 쓴 \"한글\" → " + hex(Files.readAllBytes(w)) + " · 파일 이름 \"한글.txt\" → " + pathResult);
        System.out.println("   System.out.println(\"한글\") → 다음 줄에 보여요:");
        System.out.println("   한글");
    }

    // ⑤ UTF-8 BOM(EF BB BF)은 자바 UTF-8 디코더가 지우지 않아요
    static void bom() throws Exception {
        Path p = Path.of("data/bom.csv");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
        b.write("name,age\n홍길동,30\n".getBytes(UTF8));
        Files.write(p, b.toByteArray());
        String header = Files.readAllLines(p).get(0);
        String first = header.split(",")[0];
        System.out.println("⑤ BOM 붙은 CSV 첫 줄: 길이 " + header.length() + " (\"name,age\"는 8) · 첫 칸.equals(\"name\") " + first.equals("name")
                + " · 첫 글자 U+" + String.format("%04X", (int) header.charAt(0)));
        String stripped = header.startsWith("﻿") ? header.substring(1) : header;
        byte[] u16 = "가".getBytes(StandardCharsets.UTF_16);
        System.out.println("   BOM을 떼면 equals " + stripped.split(",")[0].equals("name") + " · 참고: \"가\".getBytes(UTF_16) → " + hex(u16)
                + " (FE FF가 BOM, UTF-16은 읽을 때 BOM을 보고 지워요: \"" + new String(u16, StandardCharsets.UTF_16) + "\")");
    }

    // ⑥ 문자로 읽는 여러 방법의 속도 (같은 24 MiB 텍스트)
    static void readerSpeed() throws Exception {
        Path p = Path.of("data/text.txt");
        if (!Files.exists(p)) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < 6; i++) line.append("자바 올인원 정리 Java all-in-one ");
            try (BufferedWriter w = Files.newBufferedWriter(p)) {
                for (int i = 0; i < 100_000; i++) { w.write(line.toString()); w.write(Integer.toString(i)); w.newLine(); }
            }
        }
        double[] best = {1e9, 1e9, 1e9, 1e9};
        long[] chars = new long[4];
        for (int r = 0; r < 3; r++) {
            for (int k = 0; k < 4; k++) {
                long t = System.nanoTime(), c = 0;
                switch (k) {
                    case 0 -> { try (Reader rd = new InputStreamReader(new FileInputStream(p.toFile()), UTF8)) { while (rd.read() != -1) c++; } }
                    case 1 -> { try (Reader rd = Files.newBufferedReader(p)) { while (rd.read() != -1) c++; } }
                    case 2 -> { try (BufferedReader rd = Files.newBufferedReader(p)) { String s; while ((s = rd.readLine()) != null) c += s.length() + 1; } }
                    default -> c = Files.readString(p).length();
                }
                best[k] = Math.min(best[k], (System.nanoTime() - t) / 1e6);
                chars[k] = c;
            }
        }
        System.out.printf("⑥ %.0f MiB 텍스트(%d자): InputStreamReader.read() 한 글자씩 %.0f ms · BufferedReader.read() %.0f ms · readLine() %.0f ms · Files.readString %.0f ms%n",
                Files.size(p) / 1048576.0, chars[3], best[0], best[1], best[2], best[3]);
    }

    // ⑦ Reader.read()가 주는 건 UTF-16 코드 단위(char) — 이모지는 두 번에 나눠 와요
    static void codeUnits() throws IOException {
        Reader r = new StringReader("A😀");
        List<String> units = new ArrayList<>();
        int c;
        while ((c = r.read()) != -1) units.add(String.format("U+%04X", c));
        List<String> lines = Reader.of("첫 줄\n둘째 줄\r\n셋째 줄").readAllLines();        // 24·25에 추가
        System.out.println("⑦ \"A😀\"를 Reader.read()로: " + units + " · Reader.of(…).readAllLines() → " + lines);
    }

    static String hex(byte[] b) { return HexFormat.ofDelimiter(" ").formatHex(b).toUpperCase(); }
}
