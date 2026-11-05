import java.io.*;
import java.net.ServerSocket;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 12-01 I/O의 기초 실습 — ① fd 표 ② 1바이트씩 vs 버퍼 ⑤ flush와 sync ⑥ sync 비용 ⑦ 블로킹 스레드 상태 ⑧ 파이프 64KiB
 * (③ ④ ⑨는 PageCache.java, 시스템 콜 횟수는 SysCount.java + syscalls.sh)
 * 리눅스 기준이에요. ①은 /proc/self/fd, ⑦⑧은 sh·sleep 명령을 써요.
 */
public class IoBasics {
    static final Path DIR = Path.of("data");

    public static void main(String[] args) throws Exception {
        Files.createDirectories(DIR);
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) fdTable();
        if (only.isEmpty() || only.contains("2")) byteByByte();
        if (only.isEmpty() || only.contains("5")) flushVsSync();
        if (only.isEmpty() || only.contains("6")) syncCost();
        if (only.isEmpty() || only.contains("7")) blockingState();
        if (only.isEmpty() || only.contains("8")) pipeFull();
    }

    // ① 열린 파일은 커널 표의 번호(fd) — 파일·파이프·소켓이 모두 같은 표에
    static Map<Integer, String> fds() throws IOException {
        Map<Integer, String> m = new TreeMap<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(Path.of("/proc/self/fd"))) {
            for (Path p : ds) {
                try {
                    String target = Files.readSymbolicLink(p).toString();
                    if (!target.matches("/proc/\\d+/fd")) m.put(Integer.parseInt(p.getFileName().toString()), target);   // 목록을 읽는 디렉터리 자신은 뺌
                }
                catch (IOException e) { /* 읽는 사이 닫힌 fd는 건너뜀 */ }
            }
        }
        return m;
    }

    static void fdTable() throws Exception {
        Map<Integer, String> before = fds();
        System.out.println("① 시작할 때 열린 fd " + before.size() + "개: 0 → " + before.get(0) + " · 1 → " + before.get(1) + " · 2 → " + before.get(2));
        Path f = DIR.resolve("hello.txt");
        Files.writeString(f, "hello\n");
        try (FileInputStream in = new FileInputStream(f.toFile())) {
            before = newFds("new FileInputStream(\"data/hello.txt\")", before);
            try (ServerSocket ss = new ServerSocket(0)) {
                before = newFds("new ServerSocket(0)", before);
                Process p = new ProcessBuilder("sleep", "1").start();
                newFds("new ProcessBuilder(\"sleep\", \"1\").start()", before);
                p.destroy(); p.waitFor();
            }
        }
    }

    static Map<Integer, String> newFds(String what, Map<Integer, String> before) throws IOException {
        Map<Integer, String> now = fds(), added = new TreeMap<>(now);
        added.entrySet().removeAll(before.entrySet());
        StringBuilder sb = new StringBuilder("   " + what + " → 새 fd");
        added.forEach((k, v) -> sb.append(" ").append(k).append("(").append(v.replace(System.getProperty("user.dir") + "/", "")).append(")"));
        System.out.println(sb);
        return now;
    }

    // ② 1바이트씩 읽기 = 1바이트마다 시스템 콜 한 번
    static void byteByByte() throws Exception {
        Path f = DIR.resolve("4mb.bin");
        if (!Files.exists(f) || Files.size(f) != 4 << 20) Files.write(f, pattern(4 << 20));
        for (int round = 0; round < 2; round++) {   // 1회차는 JIT 데우기
            long t0 = System.nanoTime(), s1 = 0;
            try (InputStream in = new FileInputStream(f.toFile())) { int b; while ((b = in.read()) != -1) s1 += b; }
            long t1 = System.nanoTime(), s2 = 0;
            try (InputStream in = new BufferedInputStream(new FileInputStream(f.toFile()))) { int b; while ((b = in.read()) != -1) s2 += b; }
            long t2 = System.nanoTime(), s3 = 0;
            try (InputStream in = new FileInputStream(f.toFile())) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) != -1) for (int i = 0; i < n; i++) s3 += buf[i] & 0xFF;
            }
            long t3 = System.nanoTime();
            if (round == 1) {
                System.out.printf("② 4 MiB 읽기: FileInputStream.read() 1바이트씩 %.0f ms (%.0f ns/바이트) · BufferedInputStream.read() %.1f ms · read(byte[8192]) %.1f ms (합 같음 %b)%n",
                        (t1 - t0) / 1e6, (t1 - t0) / (double) (4 << 20), (t2 - t1) / 1e6, (t3 - t2) / 1e6, s1 == s2 && s2 == s3);
            }
        }
    }

    // ⑤ flush는 "내 버퍼 → 커널", sync는 "커널 → 디스크"
    static void flushVsSync() throws Exception {
        Path f = DIR.resolve("visible.txt");
        try (FileOutputStream fos = new FileOutputStream(f.toFile());
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            bos.write("abc".getBytes());
            long a = Files.size(f);                       // 다른 쪽에서 본 파일 크기
            bos.flush();
            long b = Files.size(f);
            fos.write("def".getBytes());                  // FileOutputStream은 버퍼가 없어 바로 커널로
            long c = Files.size(f);
            fos.getFD().sync();                           // 이제야 디스크까지 보장
            System.out.println("⑤ 버퍼에만 썼을 때 다른 쪽이 본 크기 " + a + " → flush 후 " + b + " → FileOutputStream.write 직후 " + c + " (sync 전인데도 보임)");
        }
    }

    // ⑥ 쓸 때마다 디스크까지 보내면?
    static void syncCost() throws Exception {
        byte[] rec = new byte[100];
        Arrays.fill(rec, (byte) 'x');
        int n = 1000;
        Path f = DIR.resolve("records.log");
        long t0 = System.nanoTime();
        try (FileOutputStream fos = new FileOutputStream(f.toFile())) { for (int i = 0; i < n; i++) fos.write(rec); }
        long t1 = System.nanoTime();
        try (FileOutputStream fos = new FileOutputStream(f.toFile())) { for (int i = 0; i < n; i++) { fos.write(rec); fos.getFD().sync(); } }
        long t2 = System.nanoTime();
        try (FileChannel ch = FileChannel.open(f, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.DSYNC)) {
            for (int i = 0; i < n; i++) ch.write(ByteBuffer.wrap(rec));
        }
        long t3 = System.nanoTime();
        try (FileOutputStream fos = new FileOutputStream(f.toFile())) { for (int i = 0; i < n; i++) fos.write(rec); fos.getFD().sync(); }
        long t4 = System.nanoTime();
        System.out.printf("⑥ 100바이트 기록 %d개: write만 %.1f ms · 매번 sync %.0f ms · DSYNC 채널 %.0f ms · 다 쓰고 sync 한 번 %.1f ms%n",
                n, (t1 - t0) / 1e6, (t2 - t1) / 1e6, (t3 - t2) / 1e6, (t4 - t3) / 1e6);
    }

    // ⑦ 파이프에서 데이터를 기다리는 스레드의 상태는?
    static void blockingState() throws Exception {
        Process p = new ProcessBuilder("sh", "-c", "sleep 1; echo hi").start();
        long[] waited = new long[1];
        Thread reader = new Thread(() -> {
            try {
                long t = System.nanoTime();
                int b = p.getInputStream().read();         // 데이터가 올 때까지 막힘
                waited[0] = (System.nanoTime() - t) / 1_000_000;
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }, "pipe-reader");
        BlockingQueue<String> q = new LinkedBlockingQueue<>();
        Thread taker = new Thread(() -> { try { q.take(); } catch (InterruptedException e) { } }, "queue-taker");
        Thread sleeper = new Thread(() -> { try { Thread.sleep(1000); } catch (InterruptedException e) { } }, "sleeper");
        reader.start(); taker.start(); sleeper.start();
        Thread.sleep(300);
        StackTraceElement top = reader.getStackTrace()[0];
        System.out.println("⑦ 300 ms 뒤 상태: pipe-reader " + reader.getState() + " (맨 위 프레임 " + top.getClassName() + "." + top.getMethodName() + ")"
                + " · queue-taker " + taker.getState() + " · sleeper " + sleeper.getState());
        reader.join(); q.put("done"); taker.join(); sleeper.join();
        System.out.println("   pipe-reader가 read()에서 기다린 시간 약 " + waited[0] + " ms");
    }

    // ⑧ 받는 쪽이 안 읽으면 파이프는 64 KiB에서 가득 차고, 쓰는 스레드가 멈춰요
    static void pipeFull() throws Exception {
        Process p = new ProcessBuilder("sleep", "3").start();   // 표준 입력을 절대 읽지 않는 자식
        OutputStream raw = p.getOutputStream();
        PrintStream ps = new PrintStream(raw, false);            // System.out과 같은 PrintStream
        AtomicLong written = new AtomicLong();
        Thread writer = new Thread(() -> {
            byte[] chunk = new byte[1024];
            try {
                while (true) { ps.write(chunk); ps.flush(); if (ps.checkError()) break; written.addAndGet(chunk.length); }
            } catch (Exception e) { }
        }, "writer");
        Thread logger = new Thread(() -> ps.println("한 줄만 남기고 싶은 다른 스레드"), "logger");
        writer.start();
        Thread.sleep(500);
        logger.start();
        Thread.sleep(300);
        System.out.println("⑧ 커널 파이프에 들어간 바이트 " + written.get() + " (= " + written.get() / 1024 + " KiB)에서 멈춤 · writer " + writer.getState()
                + " (" + writer.getStackTrace()[0].getMethodName() + ") · logger " + logger.getState());
        long t = System.nanoTime();
        p.destroy(); p.waitFor();
        writer.join(2000); logger.join(2000);
        System.out.printf("   자식을 끝내자 쓰기가 풀림(%.0f ms 안에) · 그 뒤 쓰기는 오류(checkError %b, Broken pipe)%n", (System.nanoTime() - t) / 1e6, ps.checkError());
    }

    static byte[] pattern(int n) {
        byte[] b = new byte[n];
        long x = 88172645463325252L;                   // xorshift: 재현 가능한 의사 무작위 바이트
        for (int i = 0; i < n; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; b[i] = (byte) x; }
        return b;
    }
}
