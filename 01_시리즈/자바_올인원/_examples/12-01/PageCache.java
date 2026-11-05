import java.io.*;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

/**
 * 12-01 실습 ③ 페이지 캐시: 차가운 읽기 vs 따뜻한 읽기  ④ 쓰기는 페이지 캐시까지(Dirty)  ⑨ 한 번에 읽는 크기별 처리량
 * 리눅스 전용이에요. 캐시 비우기는 evict.py(posix_fadvise DONTNEED, root 불필요)를 불러서 해요.
 * 사용법: java PageCache [3] [4] [9]   (처음 실행 때 data/256mb.bin을 만들어요)
 */
public class PageCache {
    static final Path BIG = Path.of("data/256mb.bin");
    static final int SIZE = 256 << 20;

    public static void main(String[] args) throws Exception {
        Files.createDirectories(BIG.getParent());
        if (!Files.exists(BIG) || Files.size(BIG) != SIZE) makeBig();
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("3")) coldWarm();
        if (only.isEmpty() || only.contains("4")) dirtyPages();
        if (only.isEmpty() || only.contains("9")) chunkSizes();
    }

    // ③ 같은 파일을 캐시를 비운 뒤(차가움), 그리고 한 번 더(따뜻함) 읽어요
    static void coldWarm() throws Exception {
        evict(BIG);
        System.out.printf("③ 캐시를 비운 직후 페이지 캐시에 올라와 있는 비율 %d%%%n", residentPercent(BIG));
        double coldRand = randomReads(), warmRand = randomReads();
        System.out.printf("   무작위 4 KiB 읽기 2000번: 차가움 %.1f μs/번 → 따뜻함 %.1f μs/번 (%.0f배)%n", coldRand, warmRand, coldRand / warmRand);
        evict(BIG);
        double coldSeq = seqRead(), warmSeq = seqRead();
        System.out.printf("   256 MiB 순서대로 읽기: 차가움 %.0f ms → 따뜻함 %.0f ms · 다 읽은 뒤 캐시 비율 %d%%%n", coldSeq, warmSeq, residentPercent(BIG));
    }

    static double randomReads() throws IOException {
        int n = 2000, pages = SIZE / 4096;
        byte[] buf = new byte[4096];
        try (RandomAccessFile raf = new RandomAccessFile(BIG.toFile(), "r")) {
            long t = System.nanoTime();
            for (int i = 0; i < n; i++) {
                long page = (i * 2654435761L) % pages;          // 곱셈 해시로 흩뜨린 위치(매번 같은 순서)
                raf.seek(page * 4096);
                raf.readFully(buf);
            }
            return (System.nanoTime() - t) / 1e3 / n;
        }
    }

    static double seqRead() throws IOException {
        byte[] buf = new byte[64 << 10];
        long t = System.nanoTime();
        try (FileInputStream in = new FileInputStream(BIG.toFile())) { while (in.read(buf) != -1) { } }
        return (System.nanoTime() - t) / 1e6;
    }

    // ④ write는 페이지 캐시에 "더러운(dirty)" 페이지를 남기고 바로 돌아와요. 디스크로 내려보내는 건 sync
    static void dirtyPages() throws Exception {
        Path f = Path.of("data/write-test.bin");
        byte[] chunk = new byte[64 << 10];
        Arrays.fill(chunk, (byte) 7);
        long d0 = meminfo("Dirty");
        long t0 = System.nanoTime();
        try (FileOutputStream fos = new FileOutputStream(f.toFile())) {
            for (int i = 0; i < 2048; i++) fos.write(chunk);     // 128 MiB
            long t1 = System.nanoTime();
            long d1 = meminfo("Dirty");
            fos.getFD().sync();
            long t2 = System.nanoTime();
            long d2 = meminfo("Dirty");
            System.out.printf("④ 128 MiB write: %.0f ms에 돌아옴 · Dirty %d → %d MiB%n", (t1 - t0) / 1e6, d0 >> 10, d1 >> 10);
            System.out.printf("   sync(): %.0f ms 걸림 · Dirty %d MiB로 줄어듦%n", (t2 - t1) / 1e6, d2 >> 10);
        }
        Files.delete(f);
    }

    // ⑨ read(byte[n])의 n을 바꿔 가며 따뜻한 파일을 끝까지 읽어요(세 번 중 가장 빠른 값)
    static void chunkSizes() throws IOException {
        seqRead(); // 캐시 데우기
        StringBuilder sb = new StringBuilder("⑨ 따뜻한 256 MiB를 read(byte[n])으로:");
        for (int n : new int[]{512, 4096, 8192, 8193, 65536, 1 << 20}) {
            byte[] buf = new byte[n];
            double best = Double.MAX_VALUE;
            for (int r = 0; r < 3; r++) {
                long t = System.nanoTime();
                try (FileInputStream in = new FileInputStream(BIG.toFile())) { while (in.read(buf) != -1) { } }
                best = Math.min(best, (System.nanoTime() - t) / 1e6);
            }
            sb.append(String.format(" n=%s %.0f ms(%.1f GB/s) ·", n >= 1 << 20 ? (n >> 20) + "Mi" : String.valueOf(n), best, SIZE / best / 1e6));
        }
        System.out.println(sb.substring(0, sb.length() - 2));
    }

    // 파일을 2 MiB 조각으로 매핑해 각 조각이 메모리에 올라와 있는지(mincore) 물어요
    static int residentPercent(Path p) throws IOException {
        try (FileChannel ch = FileChannel.open(p)) {
            long size = ch.size(), step = 2 << 20;
            int loaded = 0, total = 0;
            for (long pos = 0; pos < size; pos += step, total++) {
                MappedByteBuffer m = ch.map(FileChannel.MapMode.READ_ONLY, pos, Math.min(step, size - pos));
                if (m.isLoaded()) loaded++;
            }
            return loaded * 100 / total;
        }
    }

    static void evict(Path p) throws Exception {
        Process pr = new ProcessBuilder("python3", "evict.py", p.toString()).inheritIO().start();
        if (pr.waitFor() != 0) throw new IllegalStateException("evict.py 실패 — 리눅스와 python3가 필요해요");
    }

    static long meminfo(String key) throws IOException {   // kB
        for (String line : Files.readAllLines(Path.of("/proc/meminfo")))
            if (line.startsWith(key + ":")) return Long.parseLong(line.replaceAll("\\D+", ""));
        return -1;
    }

    static void makeBig() throws IOException {
        byte[] buf = new byte[1 << 20];
        long x = 88172645463325252L;
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(BIG.toFile()), 1 << 20)) {
            for (int mb = 0; mb < 256; mb++) {
                for (int i = 0; i < buf.length; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; buf[i] = (byte) x; }
                out.write(buf);
            }
        }
    }
}
