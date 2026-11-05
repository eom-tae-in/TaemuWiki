import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/**
 * 12-04 데코레이터로 읽는 I/O 클래스 실습 ①~⑨
 * ⑤는 /proc/self/fd로 fd를 세어서 리눅스에서만 숫자가 나와요.
 */
public class DecoDemo {
    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("data"));
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) layers();
        if (only.isEmpty() || only.contains("2")) order();
        if (only.isEmpty() || only.contains("3")) dataStreams();
        if (only.isEmpty() || only.contains("4")) forgotClose();
        if (only.isEmpty() || only.contains("5")) ctorLeak();
        if (only.isEmpty() || only.contains("6")) printWriterSwallow();
        if (only.isEmpty() || only.contains("7")) filterDefault();
        if (only.isEmpty() || only.contains("8")) checksumWhileReading();
        if (only.isEmpty() || only.contains("9")) sniffGzip();
    }

    /** 지나가는 write 호출 수와 바이트 수를 세는 염탐꾼 층 */
    static class Spy extends FilterOutputStream {
        final String name; long calls, bytes;
        Spy(String name, OutputStream out) { super(out); this.name = name; }
        @Override public void write(int b) throws IOException { calls++; bytes++; out.write(b); }
        @Override public void write(byte[] b, int off, int len) throws IOException { calls++; bytes += len; out.write(b, off, len); }
        @Override public String toString() { return String.format("%s: write %,d번 · %,d바이트", name, calls, bytes); }
    }

    // ① 층마다 지나가는 호출 수와 크기가 달라져요
    static void layers() throws IOException {
        Path f = Path.of("data/layers.gz");
        Spy a, b, c;
        try (FileOutputStream fos = new FileOutputStream(f.toFile());
             Writer w = new BufferedWriter(new OutputStreamWriter(
                     c = new Spy("C 인코더 → GZIP", new GZIPOutputStream(
                             b = new Spy("B GZIP → 버퍼", new BufferedOutputStream(
                                     a = new Spy("A 버퍼 → 파일", fos))))), StandardCharsets.UTF_8))) {
            for (int i = 0; i < 100_000; i++) { w.write("한글 줄 "); w.write(Integer.toString(i)); w.write('\n'); }
        }
        System.out.println("① BufferedWriter.write를 30만 번(10만 줄) 불렀을 때 각 층 아래로 내려간 양:");
        for (Spy s : List.of(c, b, a)) System.out.println("   " + s);
        System.out.printf("   파일 크기 %,d바이트 (압축 전 %,d바이트)%n", Files.size(f), c.bytes);
    }

    // ② 같은 층이라도 쌓는 순서에 따라 시스템 콜 수와 시간이 달라져요
    static void order() throws IOException {
        String[] names = {"Writer → GZIP → 파일 (버퍼 없음)", "Writer → GZIP → Buffered → 파일", "BufferedWriter → Writer → GZIP → Buffered → 파일"};
        double[] best = {1e9, 1e9, 1e9};
        long[] sys = new long[3];
        for (int r = 0; r < 3; r++) {
            for (int k = 0; k < 3; k++) {
                long t = System.nanoTime();
                try (FileOutputStream fos = new FileOutputStream("data/order" + k + ".gz")) {
                    Spy sp = new Spy("파일", fos);
                    OutputStream gz = k == 0 ? new GZIPOutputStream(sp) : new GZIPOutputStream(new BufferedOutputStream(sp));
                    Writer w = new OutputStreamWriter(gz, StandardCharsets.UTF_8);
                    if (k == 2) w = new BufferedWriter(w);
                    for (int i = 0; i < 300_000; i++) { w.write("line "); w.write(Integer.toString(i)); w.write('\n'); }
                    w.close();
                    sys[k] = sp.calls;
                }
                best[k] = Math.min(best[k], (System.nanoTime() - t) / 1e6);
            }
        }
        System.out.println("② 30만 줄을 gzip으로 쓰기 (세 번 중 최소):");
        for (int k = 0; k < 3; k++) System.out.printf("   %-46s %4.0f ms · 파일에 닿은 write %,d번%n", names[k], best[k], sys[k]);
    }

    // ③ DataOutputStream: 기본형을 빅 엔디언 바이트로, writeUTF는 변형된 UTF-8
    static void dataStreams() throws IOException {
        Path f = Path.of("data/ints.bin");
        double[] t = new double[2];
        long[] calls = new long[2];
        for (int k = 0; k < 2; k++) {
            long s = System.nanoTime();
            try (FileOutputStream fos = new FileOutputStream(f.toFile())) {
                Spy sp = new Spy("파일", fos);
                DataOutputStream out = new DataOutputStream(k == 0 ? sp : new BufferedOutputStream(sp));
                for (int i = 0; i < 1_000_000; i++) out.writeInt(i);
                out.close();
                calls[k] = sp.calls;
            }
            t[k] = (System.nanoTime() - s) / 1e6;
        }
        byte[] head = Arrays.copyOf(Files.readAllBytes(f), 8);
        long sum = 0;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f.toFile())))) {
            for (int i = 0; i < 1_000_000; i++) sum += in.readInt();
        }
        System.out.printf("③ writeInt 100만 번: DataOutputStream(파일) %.0f ms · write %,d번 / DataOutputStream(Buffered(파일)) %.0f ms · write %,d번%n", t[0], calls[0], t[1], calls[1]);
        System.out.println("   파일 크기 " + Files.size(f) + " · 앞 8바이트 " + hex(head) + " (0과 1이 빅 엔디언으로) · readInt로 다시 읽은 합 " + sum);
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        new DataOutputStream(bout).writeUTF("가😀");
        System.out.println("   writeUTF(\"가😀\") → " + hex(bout.toByteArray()) + " (앞 2바이트는 길이, 😀이 6바이트) · 표준 UTF-8은 " + hex("가😀".getBytes(StandardCharsets.UTF_8)));
        String tooLong;
        try { new DataOutputStream(OutputStream.nullOutputStream()).writeUTF("가".repeat(30_000)); tooLong = "됨"; }
        catch (UTFDataFormatException e) { tooLong = "UTFDataFormatException: " + e.getMessage(); }
        String eof;
        try { new DataInputStream(new ByteArrayInputStream(new byte[3])).readInt(); eof = "읽힘"; } catch (EOFException e) { eof = "EOFException"; }
        System.out.println("   한글 3만 자 writeUTF → " + tooLong + "\n   3바이트에서 readInt → " + eof);
    }

    // ④ 버퍼 층을 닫지(비우지) 않으면
    static void forgotClose() throws IOException {
        Path f = Path.of("data/forgot.txt");
        BufferedWriter w = new BufferedWriter(new FileWriter(f.toFile(), StandardCharsets.UTF_8));
        w.write("중요한 기록");
        long before = Files.size(f);
        w.flush();
        long afterFlush = Files.size(f);
        w.write(" 하나 더");
        w.close();
        System.out.println("④ BufferedWriter에 쓴 직후 파일 크기 " + before + " → flush 후 " + afterFlush + " → close 후 " + Files.size(f)
                + " (\"" + Files.readString(f) + "\")");
    }

    // ⑤ 바깥 층 생성자가 예외를 던지면, 안쪽 층은 누가 닫나
    static void ctorLeak() throws Exception {
        Path notGz = Path.of("data/plain.txt");
        Files.writeString(notGz, "이건 gzip이 아니에요");
        int f0 = fdCount();
        for (int i = 0; i < 200; i++) {
            try (InputStream in = new GZIPInputStream(new FileInputStream(notGz.toFile()))) { in.read(); }
            catch (ZipException e) { /* "Not in GZIP format" */ }
        }
        int f1 = fdCount();
        for (int i = 0; i < 200; i++) {
            try (FileInputStream raw = new FileInputStream(notGz.toFile()); InputStream in = new GZIPInputStream(raw)) { in.read(); }
            catch (ZipException e) { }
        }
        int f2 = fdCount();
        System.gc(); Thread.sleep(300);
        int f3 = fdCount();
        System.out.println("⑤ gzip 아닌 파일을 GZIPInputStream으로 200번씩: 한 줄로 감싼 try → 열린 fd " + f0 + " → " + f1 + " (+" + (f1 - f0) + ")"
                + " · 층마다 따로 선언한 try → " + f1 + " → " + f2 + " (+" + (f2 - f1) + ") · System.gc() 뒤 " + f3);
    }

    static int fdCount() {
        String[] l = new File("/proc/self/fd").list();
        return l == null ? -1 : l.length;
    }

    // ⑥ PrintWriter·PrintStream은 IOException을 삼켜요
    static void printWriterSwallow() {
        OutputStream broken = new OutputStream() {
            @Override public void write(int b) throws IOException { throw new IOException("No space left on device"); }
            @Override public void write(byte[] b, int off, int len) throws IOException { throw new IOException("No space left on device"); }
        };
        PrintWriter pw = new PrintWriter(new OutputStreamWriter(broken, StandardCharsets.UTF_8), true);
        pw.println("결제 기록 1");
        pw.println("결제 기록 2");
        String viaWriter;
        try (Writer w = new OutputStreamWriter(broken, StandardCharsets.UTF_8)) { w.write("결제 기록"); w.flush(); viaWriter = "예외 없음"; }
        catch (IOException e) { viaWriter = "IOException: " + e.getMessage(); }
        System.out.println("⑥ 쓰기마다 IOException을 던지는 스트림에 PrintWriter.println 두 번 → 예외 없음, checkError() = " + pw.checkError()
                + " · 같은 스트림에 Writer.write+flush → " + viaWriter);
    }

    // ⑦ FilterOutputStream을 상속해 write(int)만 재정의하면 덩어리 쓰기가 바이트마다 쪼개져요
    static void filterDefault() throws IOException {
        Spy below = new Spy("아래", OutputStream.nullOutputStream());
        OutputStream upper = new FilterOutputStream(below) {
            @Override public void write(int b) throws IOException { out.write(b ^ 0x20); }   // 대소문자 뒤집기 같은 변환
        };
        upper.write(new byte[1000]);
        System.out.println("⑦ write(int)만 재정의한 FilterOutputStream에 write(byte[1000]) 한 번 → 아래 스트림 " + below);
    }

    // ⑧ 읽으면서 계산하는 층: CheckedInputStream(CRC32)·DigestInputStream(SHA-256)
    static void checksumWhileReading() throws Exception {
        byte[] data = "hello".getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long copied;
        try (InputStream in = new DigestInputStream(new CheckedInputStream(new ByteArrayInputStream(data), crc), sha)) {
            copied = in.transferTo(OutputStream.nullOutputStream());
        }
        System.out.println("⑧ \"hello\"를 " + copied + "바이트 흘려보내며: CRC32 " + Long.toHexString(crc.getValue()) + " · SHA-256 " + HexFormat.of().formatHex(sha.digest()));
    }

    // ⑨ mark/reset으로 앞 2바이트를 엿보고 gzip이면 한 층 더 감싸기
    static void sniffGzip() throws IOException {
        Path gz = Path.of("data/sniff.gz"), plain = Path.of("data/plain.txt");
        try (OutputStream o = new GZIPOutputStream(new FileOutputStream(gz.toFile()))) { o.write("압축된 내용".getBytes(StandardCharsets.UTF_8)); }
        System.out.println("⑨ 내용 엿보기: sniff.gz → \"" + readMaybeGzip(gz) + "\" · plain.txt → \"" + readMaybeGzip(plain) + "\"");
    }

    static String readMaybeGzip(Path p) throws IOException {
        try (InputStream raw = new BufferedInputStream(new FileInputStream(p.toFile()))) {
            raw.mark(2);
            int b1 = raw.read(), b2 = raw.read();
            raw.reset();                                                   // 엿본 2바이트를 되돌려 놓음
            InputStream in = (b1 == 0x1F && b2 == 0x8B) ? new GZIPInputStream(raw) : raw;
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String hex(byte[] b) { return HexFormat.ofDelimiter(" ").formatHex(b).toUpperCase(); }
}
