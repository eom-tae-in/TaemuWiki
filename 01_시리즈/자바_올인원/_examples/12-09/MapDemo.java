import java.io.*;
import java.lang.foreign.*;
import java.lang.management.*;
import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 12-09 메모리 맵 파일과 제로 카피 실습 ①~⑧ (리눅스 기준: /proc/self/stat로 페이지 폴트를 세요)
 */
public class MapDemo {
    static final Path DIR = Path.of("data");
    static final Path BIG = DIR.resolve("256mb.bin");
    static final int SIZE = 256 << 20;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args); return; }
        Files.createDirectories(DIR);
        makeBig();
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) sequential();
        if (only.isEmpty() || only.contains("2")) random();
        if (only.isEmpty() || only.contains("3")) sharedWrites();
        if (only.isEmpty() || only.contains("4")) outsideHeap();
        if (only.isEmpty() || only.contains("5")) lifetime();
        if (only.isEmpty() || only.contains("6")) huge();
        if (only.isEmpty() || only.contains("7")) zeroCopy();
    }

    static void makeBig() throws IOException {
        if (Files.exists(BIG) && Files.size(BIG) == SIZE) return;
        byte[] chunk = new byte[1 << 20];
        long x = 88172645463325252L;
        try (OutputStream o = Files.newOutputStream(BIG)) {
            for (int m = 0; m < 256; m++) {
                for (int i = 0; i < chunk.length; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; chunk[i] = (byte) x; }
                o.write(chunk);
            }
        }
    }

    /** /proc/self/stat의 10번째(minflt)·12번째(majflt) 칸 */
    static long[] faults() throws IOException {
        String s = Files.readString(Path.of("/proc/self/stat"));
        String[] f = s.substring(s.lastIndexOf(')') + 2).split(" ");
        return new long[]{Long.parseLong(f[7]), Long.parseLong(f[9])};
    }

    // ① 처음부터 끝까지 읽기: read로 복사 vs 메모리 맵
    static void sequential() throws Exception {
        double[] best = {1e9, 1e9};
        long[] sums = new long[2], flt = new long[2];
        for (int r = 0; r < 3; r++) {
            try (FileChannel ch = FileChannel.open(BIG)) {
                long[] f0 = faults();
                long t = System.nanoTime(), sum = 0;
                ByteBuffer b = ByteBuffer.allocateDirect(64 << 10);
                while (ch.read(b) != -1) { b.flip(); while (b.remaining() >= 8) sum += b.getLong(); b.clear(); }
                best[0] = Math.min(best[0], (System.nanoTime() - t) / 1e6); sums[0] = sum; flt[0] = faults()[0] - f0[0];
            }
            try (FileChannel ch = FileChannel.open(BIG)) {
                long[] f0 = faults();
                long t = System.nanoTime(), sum = 0;
                MappedByteBuffer m = ch.map(FileChannel.MapMode.READ_ONLY, 0, SIZE);
                while (m.remaining() >= 8) sum += m.getLong();
                best[1] = Math.min(best[1], (System.nanoTime() - t) / 1e6); sums[1] = sum; flt[1] = faults()[0] - f0[0];
            }
        }
        System.out.printf("① 따뜻한 256 MiB를 처음부터 끝까지 long으로 더하기: read(64 KiB 다이렉트) %.0f ms · 페이지 폴트 %,d / map %.0f ms · 페이지 폴트 %,d (합 같음 %b)%n",
                best[0], flt[0], best[1], flt[1], sums[0] == sums[1]);
    }

    // ② 무작위 위치 8바이트 100만 번: pread vs 메모리 맵
    static void random() throws Exception {
        int n = 1_000_000;
        long[] pos = new long[n];
        for (int i = 0; i < n; i++) pos[i] = ((i * 2654435761L) % (SIZE / 8)) * 8;
        double[] best = {1e9, 1e9};
        long[] sums = new long[2];
        for (int r = 0; r < 3; r++) {
            try (FileChannel ch = FileChannel.open(BIG)) {
                ByteBuffer b = ByteBuffer.allocateDirect(8);
                long t = System.nanoTime(), sum = 0;
                for (long p : pos) { b.clear(); ch.read(b, p); sum += b.getLong(0); }
                best[0] = Math.min(best[0], (System.nanoTime() - t) / 1e6); sums[0] = sum;
            }
            try (FileChannel ch = FileChannel.open(BIG)) {
                MappedByteBuffer m = ch.map(FileChannel.MapMode.READ_ONLY, 0, SIZE);
                m.load();                                                  // 미리 모든 페이지를 올림
                long t = System.nanoTime(), sum = 0;
                for (long p : pos) sum += m.getLong((int) p);
                best[1] = Math.min(best[1], (System.nanoTime() - t) / 1e6); sums[1] = sum;
            }
        }
        System.out.printf("② 무작위 위치 long 100만 번: read(buf, 위치) %.0f ms (%.2f μs/번) · map %.0f ms (%.3f μs/번) · %.0f배 (합 같음 %b)%n",
                best[0], best[0] * 1000 / n, best[1], best[1] * 1000 / n, best[0] / best[1], sums[0] == sums[1]);
    }

    // ③ 맵에 쓰면 — 다른 프로세스가 바로 봐요(force 전에도). PRIVATE은 파일에 안 가요
    static void sharedWrites() throws Exception {
        Path f = DIR.resolve("shared.txt");
        Files.writeString(f, "........");
        try (FileChannel ch = FileChannel.open(f, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            MappedByteBuffer rw = ch.map(FileChannel.MapMode.READ_WRITE, 0, 8);
            rw.put(0, "HELLO".getBytes(StandardCharsets.US_ASCII));
            String other = runChild("cat", f.toString());
            MappedByteBuffer pv = ch.map(FileChannel.MapMode.PRIVATE, 0, 8);
            pv.put(0, (byte) 'J');
            String mine = StandardCharsets.US_ASCII.decode(pv.duplicate().position(0)).toString();
            rw.force();
            System.out.println("③ READ_WRITE 맵에 \"HELLO\"를 쓰자 force 전인데도 다른 프로세스(cat)가 본 내용 \"" + other.trim() + "\""
                    + "\n   PRIVATE 맵에 'J'를 쓰면 내 맵은 \"" + mine + "\" · 파일은 \"" + Files.readString(f) + "\" (복사 후 쓰기, 파일엔 안 감)");
        }
    }

    static String runChild(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).reduce("", (a, b) -> a + b + "\n");
    }

    // ④ 맵은 힙도, 다이렉트 메모리 한도도 아니에요
    static void outsideHeap() throws Exception {
        String out = runChild("java", "-Dstdout.encoding=UTF-8", "-Xmx32m", "-XX:MaxDirectMemorySize=8m", "-cp", System.getProperty("java.class.path"), "MapDemo", "child", "outside");
        System.out.println("④ -Xmx32m -XX:MaxDirectMemorySize=8m JVM에서 " + out.trim());
    }

    static void child(String[] a) throws Exception {
        if (a[1].equals("send")) { sendOnce(a[2]); return; }
        if (a[1].equals("outside")) {
            List<MappedByteBuffer> maps = new ArrayList<>();
            try (FileChannel ch = FileChannel.open(BIG)) {
                for (int i = 0; i < 4; i++) { MappedByteBuffer m = ch.map(FileChannel.MapMode.READ_ONLY, 0, SIZE); m.load(); maps.add(m); }
            }
            BufferPoolMXBean mapped = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(p -> p.getName().equals("mapped")).findFirst().orElseThrow();
            long rss = 0;
            for (String l : Files.readAllLines(Path.of("/proc/self/status"))) if (l.startsWith("VmRSS:")) rss = Long.parseLong(l.replaceAll("\\D+", "")) >> 10;
            System.out.println("256 MiB 맵 4개를 만들고 load() → 성공 · mapped 풀 " + mapped.getCount() + "개 " + (mapped.getMemoryUsed() >> 20) + " MiB · RSS " + rss + " MiB (채널은 이미 닫음)");
        }
    }

    // ⑤ 채널을 닫아도, 파일을 지워도 맵은 살아 있어요 · 파일을 줄이면 맵 끝 접근은 오류
    static void lifetime() throws Exception {
        Path f = DIR.resolve("short-lived.bin");
        Files.write(f, new byte[1 << 20]);
        MappedByteBuffer m;
        try (FileChannel ch = FileChannel.open(f, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            m = ch.map(FileChannel.MapMode.READ_WRITE, 0, 1 << 20);
        }
        m.put(10, (byte) 42);
        Files.delete(f);
        String afterDelete = "닫고 지운 뒤에도 put/get → " + m.get(10);
        Path g = DIR.resolve("truncated.bin");
        Files.write(g, new byte[1 << 20]);
        String trunc;
        try (FileChannel ch = FileChannel.open(g, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
            MappedByteBuffer mm = ch.map(FileChannel.MapMode.READ_ONLY, 0, 1 << 20);
            ch.truncate(4096);                                                 // 파일을 4 KiB로 줄임
            try { trunc = "끝쪽 읽기 → " + mm.get((1 << 20) - 1); } catch (InternalError e) { trunc = "끝쪽 읽기 → InternalError: " + e.getMessage(); }
        }
        System.out.println("⑤ " + afterDelete + "\n   맵을 만든 뒤 파일을 4 KiB로 줄이면 " + trunc);
    }

    // ⑥ 2 GiB 벽: MappedByteBuffer는 int 인덱스, MemorySegment(FFM)는 long
    static void huge() throws Exception {
        Path f = DIR.resolve("sparse-3g.bin");
        try (RandomAccessFile raf = new RandomAccessFile(f.toFile(), "rw")) { raf.setLength(3L << 30); raf.seek((3L << 30) - 1); raf.write(7); }
        String bb;
        try (FileChannel ch = FileChannel.open(f)) { ch.map(FileChannel.MapMode.READ_ONLY, 0, 3L << 30); bb = "됨"; }
        catch (IllegalArgumentException e) { bb = "IllegalArgumentException: " + e.getMessage(); }
        byte last;
        try (FileChannel ch = FileChannel.open(f); Arena arena = Arena.ofConfined()) {
            MemorySegment seg = ch.map(FileChannel.MapMode.READ_ONLY, 0, 3L << 30, arena);
            last = seg.get(ValueLayout.JAVA_BYTE, (3L << 30) - 1);
        }                                                                       // arena.close() 순간 맵이 풀림
        String du = runChild("du", "-k", f.toString()).trim().split("\\s+")[0];
        System.out.println("⑥ 3 GiB(빈 구멍 파일, 실제 디스크 " + du + " KiB) 맵: ByteBuffer → " + bb
                + " · MemorySegment(Arena) → 마지막 바이트 " + last);
        Files.delete(f);
    }

    /** strace로 시스템 콜을 세기 위한 한 번 보내기: stream | transfer */
    static void sendOnce(String how) throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0))) {
            Thread sink = new Thread(() -> {
                try (SocketChannel c = server.accept()) { ByteBuffer b = ByteBuffer.allocateDirect(1 << 20); while (c.read(b) != -1) b.clear(); }
                catch (IOException e) { }
            });
            sink.start();
            if (how.equals("stream")) {
                try (Socket s = new Socket("127.0.0.1", server.socket().getLocalPort()); InputStream in = new FileInputStream(BIG.toFile()); OutputStream out = s.getOutputStream()) {
                    byte[] buf = new byte[64 << 10]; int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                }
            } else {
                try (SocketChannel s = SocketChannel.open(server.getLocalAddress()); FileChannel fc = FileChannel.open(BIG)) {
                    long pos = 0;
                    while (pos < SIZE) pos += fc.transferTo(pos, SIZE - pos, s);
                }
            }
            sink.join();
        }
    }

    // ⑦ 파일을 소켓으로 보내기: read/write 복사 vs transferTo(sendfile)
    static void zeroCopy() throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0))) {
            Thread sink = new Thread(() -> {                                    // 받는 쪽: 버리기만 함
                ByteBuffer b = ByteBuffer.allocateDirect(1 << 20);
                while (true) {
                    try (SocketChannel c = server.accept()) { while (c.read(b) != -1) b.clear(); }
                    catch (IOException e) { return; }
                }
            });
            sink.setDaemon(true);
            sink.start();
            ThreadMXBean tm = ManagementFactory.getThreadMXBean();               // 보내는 스레드(main)의 CPU 시간만
            double[] best = {1e9, 1e9, 1e9};
            double[] cpu = new double[3];
            for (int r = 0; r < 3; r++) {
                for (int k = 0; k < 3; k++) {
                    long c0 = tm.getCurrentThreadCpuTime(), t = System.nanoTime();
                    if (k == 0) {
                        try (Socket s = new Socket("127.0.0.1", server.socket().getLocalPort()); InputStream in = new FileInputStream(BIG.toFile()); OutputStream out = s.getOutputStream()) {
                            byte[] buf = new byte[64 << 10]; int n;
                            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                        }
                    } else if (k == 1) {
                        try (SocketChannel s = SocketChannel.open(server.getLocalAddress()); FileChannel fc = FileChannel.open(BIG)) {
                            ByteBuffer b = ByteBuffer.allocateDirect(64 << 10);
                            while (fc.read(b) != -1) { b.flip(); while (b.hasRemaining()) s.write(b); b.clear(); }
                        }
                    } else {
                        try (SocketChannel s = SocketChannel.open(server.getLocalAddress()); FileChannel fc = FileChannel.open(BIG)) {
                            long pos = 0;
                            while (pos < SIZE) pos += fc.transferTo(pos, SIZE - pos, s);
                        }
                    }
                    double ms = (System.nanoTime() - t) / 1e6;
                    if (ms < best[k]) { best[k] = ms; cpu[k] = (tm.getCurrentThreadCpuTime() - c0) / 1e6; }
                }
            }
            System.out.printf("⑦ 256 MiB 파일 → 로컬 소켓(보내는 스레드 CPU): 스트림 read/write %.0f ms(CPU %.0f ms) · 채널+다이렉트 버퍼 %.0f ms(CPU %.0f ms) · transferTo %.0f ms(CPU %.0f ms)%n",
                    best[0], cpu[0], best[1], cpu[1], best[2], cpu[2]);
        }
    }
}
