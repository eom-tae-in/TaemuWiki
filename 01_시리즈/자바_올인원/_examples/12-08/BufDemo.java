import java.io.*;
import java.lang.management.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * 12-08 NIO 핵심: Buffer와 Channel 실습 ①~⑨ (⑥⑦은 자식 JVM을 띄워요)
 */
public class BufDemo {
    static final Path DIR = Path.of("data");

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args[1]); return; }
        Files.createDirectories(DIR);
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) states();
        if (only.isEmpty() || only.contains("2")) forgotFlip();
        if (only.isEmpty() || only.contains("3")) byteOrder();
        if (only.isEmpty() || only.contains("4")) views();
        if (only.isEmpty() || only.contains("5")) heapVsDirect();
        if (only.isEmpty() || only.contains("6")) tempDirectCache();
        if (only.isEmpty() || only.contains("7")) directLimit();
        if (only.isEmpty() || only.contains("8")) positionalRead();
        if (only.isEmpty() || only.contains("9")) interruptCloses();
    }

    static String show(ByteBuffer b) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < b.capacity(); i++) {
            byte v = b.array()[b.arrayOffset() + i];             // 뒤쪽 배열을 직접 봄(절대 위치 get(i)는 limit까지만 허용)
            sb.append(v == 0 ? '_' : (char) v);
            if (i < b.capacity() - 1) sb.append(' ');
        }
        return String.format("%s] position=%d limit=%d capacity=%d remaining=%d", sb, b.position(), b.limit(), b.capacity(), b.remaining());
    }

    // ① put → flip → get → compact → clear, 상태를 한 단계씩
    static void states() {
        ByteBuffer b = ByteBuffer.allocate(8);
        System.out.println("① allocate(8)              " + show(b));
        b.put((byte) 'a').put((byte) 'b').put((byte) 'c');
        System.out.println("   put a, b, c              " + show(b));
        b.flip();
        System.out.println("   flip()                   " + show(b));
        char x = (char) b.get(), y = (char) b.get();
        System.out.println("   get() → " + x + ", get() → " + y + "       " + show(b));
        b.compact();
        System.out.println("   compact()                " + show(b));
        b.put((byte) 'd').put((byte) 'e');
        System.out.println("   put d, e                 " + show(b));
        b.flip();
        System.out.println("   flip()                   " + show(b));
        b.clear();
        System.out.println("   clear()                  " + show(b) + "  ← 내용은 그대로");
        String over;
        try { ByteBuffer.allocate(2).put(new byte[3]); over = "들어감"; } catch (BufferOverflowException e) { over = "BufferOverflowException"; }
        String under;
        try { ByteBuffer.allocate(2).flip().get(); under = "읽힘"; } catch (BufferUnderflowException e) { under = "BufferUnderflowException"; }
        System.out.println("   2칸에 3바이트 put → " + over + " · flip한 빈 버퍼에서 get → " + under);
    }

    // ② flip·clear를 잊으면
    static void forgotFlip() throws IOException {
        Path src = DIR.resolve("src.txt"), dst = DIR.resolve("dst.txt");
        Files.writeString(src, "Hello, NIO!");                  // 11바이트
        try (FileChannel in = FileChannel.open(src); FileChannel out = FileChannel.open(dst, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.allocate(16);
            int n = in.read(buf);
            int w = out.write(buf);                               // 버그: flip 없이 씀
            System.out.println("② read " + n + "바이트 → flip 없이 write → " + w + "바이트 씀, 파일 내용 " + Arrays.toString(Files.readAllBytes(dst)) + " (뒤쪽 빈칸 5개)");
        }
        try (FileChannel in = FileChannel.open(src); FileChannel out = FileChannel.open(dst, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.allocate(4);              // 작은 버퍼로 반복
            int rounds = 0, zeroReads = 0;
            while (rounds++ < 20) {
                int n = in.read(buf);
                if (n == -1) break;
                if (n == 0) zeroReads++;
                buf.flip();
                out.write(buf);
                // 버그: clear()(또는 compact())를 잊음 → 버퍼가 가득 찬 채로 다음 read
            }
            System.out.println("   clear 없이 4바이트 버퍼로 반복 → 20바퀴 동안 끝나지 않음, read가 0을 돌려준 횟수 " + zeroReads + " · 파일 \"" + Files.readString(dst) + "\"");
        }
        try (FileChannel in = FileChannel.open(src); FileChannel out = FileChannel.open(dst, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.allocate(4);
            while (in.read(buf) != -1 || buf.position() > 0) {
                buf.flip();
                out.write(buf);
                buf.compact();                                    // 덜 쓴 바이트는 앞으로, 이어서 읽기
            }
            System.out.println("   flip → write → compact 반복 → \"" + Files.readString(dst) + "\"");
        }
    }

    // ③ 바이트 순서
    static void byteOrder() {
        ByteBuffer big = ByteBuffer.allocate(4).putInt(0x01020304);
        ByteBuffer little = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0x01020304);
        ByteBuffer back = ByteBuffer.wrap(big.array()).order(ByteOrder.LITTLE_ENDIAN);
        System.out.println("③ putInt(0x01020304): 기본(BIG_ENDIAN) " + HexFormat.ofDelimiter(" ").formatHex(big.array()) + " · LITTLE_ENDIAN "
                + HexFormat.ofDelimiter(" ").formatHex(little.array()) + " · 빅으로 쓴 걸 리틀로 읽으면 0x" + Integer.toHexString(back.getInt())
                + " · 이 CPU의 nativeOrder " + ByteOrder.nativeOrder());
    }

    // ④ wrap·slice·duplicate는 내용을 공유해요
    static void views() {
        byte[] arr = "abcdefgh".getBytes(StandardCharsets.US_ASCII);
        ByteBuffer whole = ByteBuffer.wrap(arr);
        ByteBuffer mid = whole.slice(2, 4);                       // cdef
        mid.put(0, (byte) 'X');
        ByteBuffer dup = whole.duplicate();
        dup.position(5);
        ByteBuffer ro = whole.asReadOnlyBuffer();
        String roPut;
        try { ro.put(0, (byte) 'Z'); roPut = "됨"; } catch (ReadOnlyBufferException e) { roPut = "ReadOnlyBufferException"; }
        System.out.println("④ slice(2,4)에 'X' 쓰기 → 원래 배열 \"" + new String(arr, StandardCharsets.US_ASCII) + "\" · duplicate의 position 5, 원본 position "
                + whole.position() + " · 읽기 전용 put → " + roPut + " · slice.hasArray " + mid.hasArray() + ", arrayOffset " + mid.arrayOffset());
    }

    // ⑤ 힙 버퍼 vs 다이렉트 버퍼
    static void heapVsDirect() throws IOException {
        Path big = DIR.resolve("256mb.bin");
        if (!Files.exists(big) || Files.size(big) != 256L << 20) {
            byte[] chunk = new byte[1 << 20];
            for (int i = 0; i < chunk.length; i++) chunk[i] = (byte) (i * 131);
            try (OutputStream o = Files.newOutputStream(big)) { for (int i = 0; i < 256; i++) o.write(chunk); }
        }
        double[] best = {1e9, 1e9, 1e9};
        for (int r = 0; r < 4; r++) {
            for (int k = 0; k < 3; k++) {
                ByteBuffer buf = k == 0 ? ByteBuffer.allocate(64 << 10) : ByteBuffer.allocateDirect(64 << 10);
                long t = System.nanoTime();
                if (k < 2) {
                    try (FileChannel ch = FileChannel.open(big)) { while (ch.read(buf) != -1) buf.clear(); }
                } else {
                    try (InputStream in = Files.newInputStream(big)) { byte[] a = new byte[64 << 10]; while (in.read(a) != -1) { } }
                }
                if (r > 0) best[k] = Math.min(best[k], (System.nanoTime() - t) / 1e6);
            }
        }
        long t0 = System.nanoTime();
        for (int i = 0; i < 2000; i++) ByteBuffer.allocate(1 << 20);
        long t1 = System.nanoTime();
        for (int i = 0; i < 2000; i++) ByteBuffer.allocateDirect(1 << 20);
        long t2 = System.nanoTime();
        System.out.printf("⑤ 따뜻한 256 MiB를 64 KiB 버퍼로: FileChannel+힙 %.0f ms · FileChannel+다이렉트 %.0f ms · InputStream+byte[] %.0f ms%n", best[0], best[1], best[2]);
        System.out.printf("   1 MiB 버퍼 2000개 만들기: allocate %.0f ms · allocateDirect %.0f ms%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6);
    }

    static BufferPoolMXBean pool(String name) {
        return ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream().filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    // ⑥ 큰 힙 버퍼로 채널에 쓰면 — 스레드마다 숨은 다이렉트 버퍼가 남아요
    static void tempDirectCache() throws Exception {
        for (String opt : new String[]{"", "-Djdk.nio.maxCachedBufferSize=1048576"}) {
            List<String> cmd = new ArrayList<>(List.of("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
            if (!opt.isEmpty()) cmd.add(1, opt);
            cmd.addAll(List.of("BufDemo", "child", "tempcache"));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("Picked")).findFirst().orElse("");
            p.waitFor();
            System.out.println((opt.isEmpty() ? "⑥ 기본 설정" : "   " + opt) + " → " + out);
        }
    }

    static void child(String what) throws Exception {
        switch (what) {
            case "tempcache" -> {
                int threads = 4;
                CyclicBarrier ready = new CyclicBarrier(threads + 1), go = new CyclicBarrier(threads + 1), done = new CyclicBarrier(threads + 1);
                ExecutorService ex = Executors.newFixedThreadPool(threads);
                for (int t = 0; t < threads; t++) {
                    int id = t;
                    ex.submit(() -> {
                        ByteBuffer heap = ByteBuffer.allocate(32 << 20);          // 32 MiB 힙 버퍼(미리 만들어 둠)
                        Arrays.fill(heap.array(), (byte) 1);
                        ready.await(); go.await();
                        try (FileChannel ch = FileChannel.open(DIR.resolve("tmp" + id + ".bin"), StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                            ch.write(heap);                                       // 힙 버퍼를 채널에 한 번 씀
                        }
                        done.await();
                        Thread.sleep(1000);                                       // 스레드는 아직 살아 있음
                        return null;
                    });
                }
                ready.await();
                long before = rssMiB();
                go.await(); done.await();
                long after = rssMiB();
                System.out.printf("32 MiB 힙 버퍼를 스레드 4개가 채널에 한 번씩 쓰기 전후 프로세스 메모리(RSS) %d MiB → %d MiB (+%d)%n", before, after, after - before);
                ex.shutdown();
            }
            case "limit" -> {
                List<ByteBuffer> keep = new ArrayList<>();
                try {
                    while (true) keep.add(ByteBuffer.allocateDirect(1 << 20));
                } catch (OutOfMemoryError e) {
                    System.out.println(keep.size() + "개 만든 뒤 실패 → OutOfMemoryError: " + e.getMessage() + " · 힙 사용량은 "
                            + ((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20) + " MiB");
                }
            }
            default -> throw new IllegalArgumentException(what);
        }
    }

    static long rssMiB() throws IOException {
        for (String l : Files.readAllLines(Path.of("/proc/self/status")))
            if (l.startsWith("VmRSS:")) return Long.parseLong(l.replaceAll("\\D+", "")) >> 10;
        return -1;
    }

    // ⑦ 다이렉트 메모리는 힙 밖이라 따로 한도가 있어요
    static void directLimit() throws Exception {
        Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-XX:MaxDirectMemorySize=64m", "-Xmx512m", "-cp", System.getProperty("java.class.path"), "BufDemo", "child", "limit")
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("Picked")).findFirst().orElse("");
        p.waitFor();
        System.out.println("⑦ -XX:MaxDirectMemorySize=64m에서 1 MiB 다이렉트 버퍼를 계속 만들면 " + out);
    }

    // ⑧ 위치를 지정해 읽기(pread) — 채널의 position은 그대로
    static void positionalRead() throws Exception {
        Path f = DIR.resolve("256mb.bin");
        try (FileChannel ch = FileChannel.open(f)) {
            ch.position(100);
            ExecutorService ex = Executors.newFixedThreadPool(4);
            List<Future<Long>> fs = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                long start = (long) t * (64 << 20);
                fs.add(ex.submit(() -> {
                    ByteBuffer b = ByteBuffer.allocateDirect(1 << 20);
                    long sum = 0;
                    for (long pos = start; pos < start + (64 << 20); pos += b.capacity()) {
                        b.clear();
                        ch.read(b, pos);                                    // 위치 지정 읽기
                        b.flip();
                        while (b.hasRemaining()) sum += b.get() & 0xFF;
                    }
                    return sum;
                }));
            }
            long total = 0;
            for (Future<Long> fu : fs) total += fu.get();
            ex.shutdown();
            System.out.println("⑧ 한 FileChannel을 스레드 4개가 64 MiB씩 read(buf, 위치)로 나눠 읽음 → 합 " + total + " · 그 뒤 채널 position " + ch.position() + " (그대로 100)");
        }
    }

    // ⑨ 채널 I/O 중인 스레드를 인터럽트하면 채널이 닫혀요
    static void interruptCloses() throws Exception {
        Path f = DIR.resolve("256mb.bin");
        try (FileChannel ch = FileChannel.open(f)) {
            String[] r = new String[2];
            Thread reader = new Thread(() -> {
                ByteBuffer b = ByteBuffer.allocate(1 << 20);
                try { while (true) { b.clear(); if (ch.read(b) == -1) ch.position(0); } }
                catch (IOException e) { r[0] = e.getClass().getSimpleName(); }
            });
            reader.start();
            Thread.sleep(100);
            reader.interrupt();
            reader.join();
            try { ch.read(ByteBuffer.allocate(10), 0); r[1] = "읽힘"; } catch (IOException e) { r[1] = e.getClass().getSimpleName(); }
            System.out.println("⑨ 읽던 스레드를 interrupt() → 그 스레드 " + r[0] + " · 같은 채널을 쓰는 다른 코드 → " + r[1] + " · ch.isOpen() " + ch.isOpen());
        }
    }
}
