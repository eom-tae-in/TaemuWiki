import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 12-02 바이트 스트림 실습 ①~⑩
 * ⑦⑧은 sh·printf·sleep을 쓰는 자식 프로세스로 "조금씩 도착하는" 입력을 만들어요(리눅스·macOS).
 */
public class ByteDemo {
    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("data"));
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) intNotByte();
        if (only.isEmpty() || only.contains("2")) signTrap();
        if (only.isEmpty() || only.contains("3")) writeLow8();
        if (only.isEmpty() || only.contains("4")) shortRead();
        if (only.isEmpty() || only.contains("5")) brokenCopy();
        if (only.isEmpty() || only.contains("6")) defaultReadCost();
        if (only.isEmpty() || only.contains("7")) availableTrap();
        if (only.isEmpty() || only.contains("8")) closeAndSkip();
        if (only.isEmpty() || only.contains("9")) baosGrowth();
        if (only.isEmpty() || only.contains("10")) copyWays();
    }

    // ① read()는 왜 int를 돌려줄까 — 0~255와 -1(끝)을 구별하려고
    static void intNotByte() throws IOException {
        InputStream in = new ByteArrayInputStream(new byte[]{0x00, 0x7F, (byte) 0x80, (byte) 0xFF});
        List<Integer> got = new ArrayList<>();
        int b;
        while ((b = in.read()) != -1) got.add(b);
        got.add(in.read());
        System.out.println("① read()가 돌려준 값: " + got + "  (마지막 -1은 '끝')");
    }

    // ② byte로 받으면 0xFF와 -1(끝)을 구별할 수 없어요
    static void signTrap() throws IOException {
        byte[] data = {10, (byte) 0xFF, 20, 30};
        InputStream in = new ByteArrayInputStream(data);
        int count = 0;
        byte b;
        while ((b = (byte) in.read()) != -1) count++;        // 버그: byte로 먼저 바꿈
        byte[] arr = new ByteArrayInputStream(data).readAllBytes();
        System.out.println("② (byte)로 받은 반복문이 센 개수 " + count + " (실제 4) · 배열로 읽은 값 " + Arrays.toString(arr)
                + " · & 0xFF → " + (arr[1] & 0xFF));
    }

    // ③ write(int)는 아래 8비트만 써요
    static void writeLow8() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int v : new int[]{65, 256, 321, -1, 0x1234}) out.write(v);
        System.out.println("③ write(65), write(256), write(321), write(-1), write(0x1234) → 바이트 " + Arrays.toString(out.toByteArray())
                + " (부호 없이 " + Arrays.toString(unsigned(out.toByteArray())) + ")");
    }

    // ④ read(buf)는 "최대 len개"까지 — 덜 채우고 돌아올 수 있어요
    static void shortRead() throws Exception {
        byte[] buf = new byte[10];
        InputStream seq = new SequenceInputStream(new ByteArrayInputStream("abc".getBytes()), new ByteArrayInputStream("defg".getBytes()));
        int r1 = seq.read(buf), r2 = seq.read(buf), r3 = seq.read(buf);
        InputStream seq2 = new SequenceInputStream(new ByteArrayInputStream("abc".getBytes()), new ByteArrayInputStream("defg".getBytes()));
        int n = seq2.readNBytes(buf, 0, 10);
        System.out.println("④ SequenceInputStream.read(byte[10]) → " + r1 + ", " + r2 + ", " + r3 + " · readNBytes(buf, 0, 10) → " + n);
        Process p = new ProcessBuilder("sh", "-c", "printf abc; sleep 0.2; printf defgh; sleep 0.2; printf ij").start();
        List<Integer> counts = new ArrayList<>();
        try (InputStream in = p.getInputStream()) { int k; while ((k = in.read(buf)) != -1) counts.add(k); }
        p.waitFor();
        System.out.println("   자식 프로세스 파이프에서 read(byte[10]) → " + counts + " (10바이트를 한 번에 주지 않음)");
    }

    // ⑤ "read 한 번이면 가득 찬다"고 믿은 복사 코드
    static void brokenCopy() throws Exception {
        byte[] src = new byte[100_000];
        for (int i = 0; i < src.length; i++) src[i] = (byte) (i * 31 + 7);
        Path f = Path.of("data/src.bin");
        Files.write(f, src);
        String cmd = "cat " + f;                                   // 파이프로 흘려보내 조각 크기를 운영체제에 맡김
        byte[] bad = copy(cmd, false), good = copy(cmd, true);
        System.out.println("⑤ 10만 바이트를 파이프로 복사: write(buf) 버전 " + bad.length + "바이트, 원본과 같음 " + Arrays.equals(bad, src)
                + " · write(buf, 0, n) 버전 " + good.length + "바이트, 같음 " + Arrays.equals(good, src));
    }

    static byte[] copy(String cmd, boolean correct) throws Exception {
        Process p = new ProcessBuilder("sh", "-c", cmd).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try (InputStream in = p.getInputStream()) {
            int n;
            while ((n = in.read(buf)) != -1) {
                if (correct) out.write(buf, 0, n);
                else out.write(buf);                              // 버그: n과 상관없이 버퍼 전체를 씀
            }
        }
        p.waitFor();
        return out.toByteArray();
    }

    // ⑥ 메서드 하나만 재정의했을 때: InputStream은 read()를 바이트마다 부르고, FilterInputStream은 read()를 건너뛰어요
    static void defaultReadCost() throws IOException {
        int[] calls = {0};
        InputStream onlyRead = new InputStream() {
            int left = 10_000;
            @Override public int read() { calls[0]++; return left-- > 0 ? 7 : -1; }
        };
        int n = onlyRead.read(new byte[8192]);
        class Counting extends FilterInputStream {
            long count;
            Counting(InputStream in) { super(in); }
            @Override public int read() throws IOException { int b = super.read(); if (b != -1) count++; return b; }
        }
        Counting c = new Counting(new ByteArrayInputStream(new byte[1000]));
        c.read();
        c.read(new byte[100]);
        int rest = c.readAllBytes().length;
        System.out.println("⑥ read()만 구현한 InputStream: read(byte[8192]) 한 번 → " + n + "바이트, 그동안 read() 호출 " + calls[0] + "번"
                + "\n   read()만 재정의한 FilterInputStream으로 1000바이트를 다 읽음(1 + 100 + " + rest + ") → 센 바이트 " + c.count);
    }

    // ⑦ available()은 "지금 막히지 않고 읽을 수 있는 양"일 뿐, 남은 전체 크기가 아니에요
    static void availableTrap() throws Exception {
        Path f = Path.of("data/src.bin");
        int fileAvail;
        try (InputStream in = new FileInputStream(f.toFile())) { fileAvail = in.available(); }
        Process p = new ProcessBuilder("sh", "-c", "printf 12345; sleep 0.3; printf 67890").start();
        try (InputStream in = p.getInputStream()) {
            Thread.sleep(150);
            int a = in.available();
            byte[] buf = new byte[a];
            int n = in.read(buf);
            byte[] rest = in.readAllBytes();
            System.out.println("⑦ 파일 available() " + fileAvail + " (남은 크기) · 파이프 available() " + a + " → new byte[available()]로 읽은 것 \""
                    + new String(buf, 0, n) + "\", 뒤늦게 온 \"" + new String(rest) + "\"는 놓침");
        }
        p.waitFor();
    }

    // ⑧ close 뒤의 동작은 스트림마다 달라요 · skip vs skipNBytes
    static void closeAndSkip() throws Exception {
        FileInputStream fin = new FileInputStream("data/src.bin");
        fin.close();
        fin.close();                                              // 두 번 닫아도 괜찮음
        String fileMsg;
        try { fin.read(); fileMsg = "읽힘"; } catch (IOException e) { fileMsg = e.getClass().getSimpleName() + "(\"" + e.getMessage() + "\")"; }
        ByteArrayInputStream bin = new ByteArrayInputStream(new byte[]{1, 2, 3});
        bin.close();
        int afterClose = bin.read();
        long skipped, after;
        try (FileInputStream f = new FileInputStream("data/src.bin")) { skipped = f.skip(200_000); after = f.read(); }
        String fileSkipN;
        try (FileInputStream f = new FileInputStream("data/src.bin")) { f.skipNBytes(200_000); fileSkipN = "예외 없음"; } catch (EOFException e) { fileSkipN = "EOFException"; }
        String eof;
        try { new ByteArrayInputStream(new byte[3]).skipNBytes(5); eof = "예외 없음"; } catch (EOFException e) { eof = "EOFException"; }
        System.out.println("⑧ 닫은 FileInputStream.read() → " + fileMsg + " · 닫은 ByteArrayInputStream.read() → " + afterClose
                + "\n   10만 바이트 파일에서 skip(200000) → " + skipped + " (끝을 넘어도 그대로), 다음 read() → " + after
                + " · 같은 파일 skipNBytes(200000) → " + fileSkipN + " · 3바이트 ByteArrayInputStream.skipNBytes(5) → " + eof);
    }

    // ⑨ ByteArrayOutputStream은 두 배씩 자라고, toByteArray()는 복사본을 줘요
    static void baosGrowth() throws IOException {
        class Peek extends ByteArrayOutputStream { int cap() { return buf.length; } }
        Peek out = new Peek();
        List<Integer> caps = new ArrayList<>();
        caps.add(out.cap());
        for (int i = 0; i < 1000; i++) { out.write(i); if (out.cap() != caps.get(caps.size() - 1)) caps.add(out.cap()); }
        byte[] a = out.toByteArray(), b = out.toByteArray();
        System.out.println("⑨ 1000바이트를 쓰는 동안 내부 배열 크기 " + caps + " · size() " + out.size()
                + " · toByteArray() 두 번이 같은 배열? " + (a == b));
    }

    // ⑩ 복사 세 가지: 손으로 쓴 반복문 · transferTo · Files.copy
    static void copyWays() throws Exception {
        Path src = Path.of("data/64mb.bin");
        if (!Files.exists(src)) {
            byte[] chunk = new byte[1 << 20];
            for (int i = 0; i < chunk.length; i++) chunk[i] = (byte) (i * 131 + 17);
            try (OutputStream o = new FileOutputStream(src.toFile())) { for (int i = 0; i < 64; i++) o.write(chunk); }
        }
        double[] best = {1e9, 1e9, 1e9};
        for (int r = 0; r < 3; r++) {
            for (int k = 0; k < 3; k++) {
                Path dst = Path.of("data/copy" + k + ".bin");
                Files.deleteIfExists(dst);
                long t = System.nanoTime();
                if (k == 0) {
                    try (InputStream in = new FileInputStream(src.toFile()); OutputStream out = new FileOutputStream(dst.toFile())) {
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    }
                } else if (k == 1) {
                    try (InputStream in = new FileInputStream(src.toFile()); OutputStream out = new FileOutputStream(dst.toFile())) { in.transferTo(out); }
                } else {
                    Files.copy(src, dst);
                }
                best[k] = Math.min(best[k], (System.nanoTime() - t) / 1e6);
            }
        }
        boolean same = Arrays.equals(Files.readAllBytes(src), Files.readAllBytes(Path.of("data/copy1.bin")));
        System.out.printf("⑩ 64 MiB 파일 복사(세 번 중 최소): 8 KiB 반복문 %.0f ms · transferTo %.0f ms · Files.copy %.0f ms (내용 같음 %b)%n",
                best[0], best[1], best[2], same);
    }

    static int[] unsigned(byte[] b) {
        int[] r = new int[b.length];
        for (int i = 0; i < b.length; i++) r[i] = b[i] & 0xFF;
        return r;
    }
}
