import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Stream;

/**
 * 12-06 파일 다루기 실전 실습 ①~⑨ (리눅스 기준. ①⑦은 자식 JVM을 띄워요, ⑧은 /dev/shm이 tmpfs여야 해요)
 */
public class FileOps {
    static final Path WORK = Path.of("data").toAbsolutePath();
    static final Path BIG = WORK.resolve("big.log");

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args); return; }
        Files.createDirectories(WORK);
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) bigFileMemory();
        if (only.isEmpty() || only.contains("2")) lineSpeed();
        if (only.isEmpty() || only.contains("3")) traverse();
        if (only.isEmpty() || only.contains("4")) traverseErrors();
        if (only.isEmpty() || only.contains("5")) deleteAndCopyTree();
        if (only.isEmpty() || only.contains("6")) readersSeeHalfWritten();
        if (only.isEmpty() || only.contains("7")) crashWhileWriting();
        if (only.isEmpty() || only.contains("8")) crossFsMove();
        if (only.isEmpty() || only.contains("9")) tempFiles();
    }

    static void makeBig() throws IOException {
        if (Files.exists(BIG) && Files.size(BIG) > 200_000_000) return;
        try (BufferedWriter w = Files.newBufferedWriter(BIG)) {
            for (int i = 0; i < 2_600_000; i++) {
                w.write("2026-10-23T12:00:00 INFO  [worker-" + (i % 16) + "] order=" + i + " status=OK amount=" + (i * 37 % 100000));
                w.newLine();
            }
        }
    }

    // ① 큰 파일을 통째로 vs 흘려 가며 — 힙 64 MB로 제한한 자식 JVM에서
    static void bigFileMemory() throws Exception {
        makeBig();
        System.out.printf("① %,d바이트(약 %d MB) 로그를 힙 64 MB(-Xmx64m) JVM에서 읽으면:%n", Files.size(BIG), Files.size(BIG) >> 20);
        for (String mode : new String[]{"readAllLines", "readString", "lines", "bufferedReader"}) {
            Process p = new ProcessBuilder("java", "-Xmx64m", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "FileOps", "child", mode, BIG.toString())
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.startsWith("Picked up")).findFirst().orElse("");
            p.waitFor();
            System.out.printf("   %-26s → %s%n", "Files." + mode.replace("bufferedReader", "newBufferedReader+readLine"), out);
        }
    }

    static void child(String[] a) throws Exception {
        Path p = Path.of(a[2]);
        long t = System.nanoTime();
        try {
            long n = switch (a[1]) {
                case "readAllLines" -> Files.readAllLines(p).size();
                case "readString" -> Files.readString(p).lines().count();
                case "lines" -> { try (Stream<String> s = Files.lines(p)) { yield s.filter(l -> l.contains("worker-3]")).count(); } }
                case "bufferedReader" -> {
                    long c = 0;
                    try (BufferedReader r = Files.newBufferedReader(p)) { String l; while ((l = r.readLine()) != null) if (l.contains("worker-3]")) c++; }
                    yield c;
                }
                case "write" -> { childWrite(p, false); yield 0; }
                case "writeAtomic" -> { childWrite(p, true); yield 0; }
                default -> throw new IllegalArgumentException(a[1]);
            };
            System.out.printf("성공 · 결과 %,d · %.0f ms%n", n, (System.nanoTime() - t) / 1e6);
        } catch (OutOfMemoryError e) {
            System.out.println("OutOfMemoryError: " + e.getMessage());
        }
    }

    // ② 같은 파일에서 worker-3의 줄 세기 — 방법별 시간
    static void lineSpeed() throws IOException {
        makeBig();
        double[] best = {1e9, 1e9, 1e9};
        long[] res = new long[3];
        for (int r = 0; r < 3; r++) {
            long t = System.nanoTime();
            try (Stream<String> s = Files.lines(BIG)) { res[0] = s.filter(l -> l.contains("worker-3]")).count(); }
            long t1 = System.nanoTime();
            try (BufferedReader rd = Files.newBufferedReader(BIG)) { long c = 0; String l; while ((l = rd.readLine()) != null) if (l.contains("worker-3]")) c++; res[1] = c; }
            long t2 = System.nanoTime();
            try (BufferedReader rd = Files.newBufferedReader(BIG)) { res[2] = rd.lines().parallel().filter(l -> l.contains("worker-3]")).count(); }
            long t3 = System.nanoTime();
            best[0] = Math.min(best[0], (t1 - t) / 1e6); best[1] = Math.min(best[1], (t2 - t1) / 1e6); best[2] = Math.min(best[2], (t3 - t2) / 1e6);
        }
        System.out.printf("② worker-3 줄 세기(세 번 중 최소): Files.lines %.0f ms · readLine 반복 %.0f ms · BufferedReader.lines().parallel() %.0f ms (결과 %,d / %,d / %,d)%n",
                best[0], best[1], best[2], res[0], res[1], res[2]);
    }

    static Path makeTree() throws IOException {
        Path root = WORK.resolve("tree");
        if (Files.exists(root)) return root;
        for (int a = 0; a < 10; a++)
            for (int b = 0; b < 10; b++) {
                Path d = root.resolve("d" + a).resolve("s" + b);
                Files.createDirectories(d);
                for (int f = 0; f < 200; f++) Files.writeString(d.resolve("f" + f + ".txt"), "x".repeat(f % 50));
            }
        return root;
    }

    // ③ 폴더 2만 개 파일 훑기 — list·walk·find·walkFileTree
    static void traverse() throws IOException {
        Path root = makeTree();
        long top;
        try (Stream<Path> s = Files.list(root)) { top = s.count(); }
        double[] best = {1e9, 1e9, 1e9};
        long[] sums = new long[3];
        for (int r = 0; r < 3; r++) {
            long t = System.nanoTime();
            try (Stream<Path> s = Files.walk(root)) {
                sums[0] = s.filter(Files::isRegularFile).mapToLong(p -> { try { return Files.size(p); } catch (IOException e) { throw new UncheckedIOException(e); } }).sum();
            }
            long t1 = System.nanoTime();
            try (Stream<Path> s = Files.find(root, Integer.MAX_VALUE, (p, at) -> at.isRegularFile() && at.size() > 40)) { sums[1] = s.count(); }
            long t2 = System.nanoTime();
            long[] total = {0};
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes at) { total[0] += at.size(); return FileVisitResult.CONTINUE; }
            });
            sums[2] = total[0];
            long t3 = System.nanoTime();
            best[0] = Math.min(best[0], (t1 - t) / 1e6); best[1] = Math.min(best[1], (t2 - t1) / 1e6); best[2] = Math.min(best[2], (t3 - t2) / 1e6);
        }
        System.out.printf("③ 폴더 110개 · 파일 2만 개: Files.list(최상위) %d개%n   walk + isRegularFile + size %.0f ms (합 %,d) · find(속성으로 거르기) %.0f ms (40바이트 넘는 파일 %,d개) · walkFileTree(속성 받기) %.0f ms (합 %,d)%n",
                top, best[0], sums[0], best[1], sums[1], best[2], sums[2]);
    }

    // ④ 순회 중 오류 — 링크 고리를 만나면
    static void traverseErrors() throws IOException {
        Path root = WORK.resolve("loop");
        if (!Files.exists(root)) {
            Files.createDirectories(root.resolve("a/b"));
            Files.writeString(root.resolve("a/b/file.txt"), "ok");
            Files.createSymbolicLink(root.resolve("a/b/up"), root.resolve("a"));       // a/b/up → a (고리)
        }
        long noFollow;
        try (Stream<Path> s = Files.walk(root)) { noFollow = s.count(); }
        String follow;
        try (Stream<Path> s = Files.walk(root, FileVisitOption.FOLLOW_LINKS)) { follow = s.count() + "개"; }
        catch (UncheckedIOException e) { follow = "UncheckedIOException ← " + e.getCause().getClass().getSimpleName(); }
        List<String> failed = new ArrayList<>();
        int[] files = {0};
        Files.walkFileTree(root, EnumSet.of(FileVisitOption.FOLLOW_LINKS), Integer.MAX_VALUE, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes at) { files[0]++; return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFileFailed(Path f, IOException e) { failed.add(root.relativize(f) + " (" + e.getClass().getSimpleName() + ")"); return FileVisitResult.CONTINUE; }
        });
        System.out.println("④ a/b/up → a 고리: walk(기본, 링크 안 따라감) " + noFollow + "개 · walk(FOLLOW_LINKS) → " + follow
                + "\n   walkFileTree(FOLLOW_LINKS) → 파일 " + files[0] + "개 방문, visitFileFailed " + failed + " 받고 계속");
    }

    // ⑤ 폴더 통째로 지우기·복사하기
    static void deleteAndCopyTree() throws IOException {
        Path src = makeTree(), dst = WORK.resolve("tree-copy");
        deleteTree(dst);
        long t = System.nanoTime();
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes at) throws IOException {
                Files.createDirectories(dst.resolve(src.relativize(d))); return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes at) throws IOException {
                Files.copy(f, dst.resolve(src.relativize(f)), StandardCopyOption.COPY_ATTRIBUTES); return FileVisitResult.CONTINUE; }
        });
        long t1 = System.nanoTime();
        String plainDelete;
        try { Files.delete(dst); plainDelete = "지워짐"; } catch (DirectoryNotEmptyException e) { plainDelete = "DirectoryNotEmptyException"; }
        deleteTree(dst);
        long t2 = System.nanoTime();
        System.out.printf("⑤ 2만 개 트리 복사 %.0f ms · Files.delete(폴더) → %s · 안쪽부터 지우기 %.0f ms → 남은 것 %b%n",
                (t1 - t) / 1e6, plainDelete, (t2 - t1) / 1e6, Files.exists(dst));
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return;
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes at) throws IOException { Files.delete(f); return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                if (e != null) throw e;
                Files.delete(d); return FileVisitResult.CONTINUE; }
        });
    }

    // ⑥ 쓰는 동안 다른 스레드가 읽으면 — 덮어쓰기 vs 임시 파일 + 원자적 이동
    static void readersSeeHalfWritten() throws Exception {
        Path target = WORK.resolve("config.txt");
        for (int mode = 0; mode < 2; mode++) {
            write(target, 0, mode == 1);
            AtomicBoolean done = new AtomicBoolean();
            AtomicInteger reads = new AtomicInteger(), broken = new AtomicInteger(), missing = new AtomicInteger();
            Thread reader = new Thread(() -> {
                while (!done.get()) {
                    try {
                        String s = Files.readString(target);
                        reads.incrementAndGet();
                        if (!(s.startsWith("BEGIN") && s.endsWith("END\n"))) broken.incrementAndGet();
                    } catch (NoSuchFileException e) { missing.incrementAndGet(); }
                    catch (IOException e) { throw new UncheckedIOException(e); }
                }
            });
            reader.start();
            for (int v = 1; v <= 300; v++) write(target, v, mode == 1);
            done.set(true);
            reader.join();
            System.out.printf("⑥ %-34s 설정 파일 300번 고쳐 쓰는 동안 읽기 %,d번 → 반쯤 쓴 내용 %,d번 · 파일 없음 %d번%n",
                    mode == 0 ? "그 자리에 덮어쓰기(Files.write):" : "임시 파일 + ATOMIC_MOVE:", reads.get(), broken.get(), missing.get());
        }
    }

    static byte[] content(int version, int kb) {
        StringBuilder sb = new StringBuilder("BEGIN v" + version + "\n");
        while (sb.length() < kb * 1024) sb.append("key").append(sb.length()).append("=value\n");
        return sb.append("END\n").toString().getBytes(StandardCharsets.UTF_8);
    }

    static void write(Path target, int version, boolean atomic) throws IOException {
        byte[] data = content(version, 256);
        if (!atomic) { Files.write(target, data); return; }
        Path tmp = Files.createTempFile(target.getParent(), target.getFileName() + ".", ".tmp");
        try {
            try (FileChannel ch = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                ch.write(java.nio.ByteBuffer.wrap(data));
                ch.force(true);                                              // 내용을 디스크까지(12-01)
            }
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    // ⑦ 쓰다가 프로세스가 죽으면 — 자식 JVM을 쓰는 도중에 강제 종료
    static void crashWhileWriting() throws Exception {
        for (String mode : new String[]{"write", "writeAtomic"}) {
            Path target = WORK.resolve("report-" + mode + ".txt");
            write(target, 0, false);                                         // 먼저 온전한 옛 버전(v0)
            List<String> seen = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                Process p = new ProcessBuilder("java", "-cp", System.getProperty("java.class.path"), "FileOps", "child", mode, target.toString())
                        .redirectErrorStream(true).start();
                BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream()));
                while (!"start".equals(out.readLine())) { }                  // 자식이 쓰기를 시작했다고 알릴 때까지
                Thread.sleep(20 + i * 13);
                p.destroyForcibly().waitFor();                               // kill -9
                if (!Files.exists(target)) { seen.add("없음"); continue; }
                String s = Files.readString(target);
                String ver = s.startsWith("BEGIN") ? s.substring(6, s.indexOf('\n')) : "?";
                seen.add(s.endsWith("END\n") ? ver + " 온전" : "잘림(" + (Files.size(target) >> 20) + " MB)");
            }
            long leftovers;
            try (Stream<Path> st = Files.list(WORK)) { leftovers = st.filter(x -> x.getFileName().toString().startsWith("report-" + mode + ".txt.")).count(); }
            System.out.printf("⑦ %-12s 쓰는 도중 kill -9 여덟 번 → %s · 남은 임시 파일 %d%n", mode, seen, leftovers);
        }
    }

    static void childWrite(Path target, boolean atomic) throws IOException {
        byte[] full = content(0, 8 * 1024);                                   // 8 MB 보고서 본문을 미리 만들어 둠
        int nl = 0; while (full[nl] != '\n') nl++;
        byte[] body = Arrays.copyOfRange(full, nl + 1, full.length);
        System.out.println("start");
        System.out.flush();
        for (int v = 1; v <= 100_000; v++) {                                  // 죽을 때까지 같은 보고서를 계속 다시 씀
            byte[] head = ("BEGIN v" + v + "\n").getBytes(StandardCharsets.UTF_8);
            Path dst = atomic ? Files.createTempFile(target.getParent(), target.getFileName() + ".", ".tmp") : target;
            try (OutputStream o = Files.newOutputStream(dst)) {
                o.write(head);
                for (int off = 0; off < body.length; off += 64 * 1024) o.write(body, off, Math.min(64 * 1024, body.length - off));
            }
            if (atomic) Files.move(dst, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // ⑧ ATOMIC_MOVE는 같은 파일 시스템 안에서만
    static void crossFsMove() throws IOException {
        Path shm = Path.of("/dev/shm");
        if (!Files.isDirectory(shm)) { System.out.println("⑧ /dev/shm이 없어 건너뜀"); return; }
        Path tmp = Files.createTempFile(shm, "move", ".tmp");
        Files.writeString(tmp, "다른 파일 시스템에서 왔어요");
        String atomic;
        try { Files.move(tmp, WORK.resolve("moved.txt"), StandardCopyOption.ATOMIC_MOVE); atomic = "성공"; }
        catch (AtomicMoveNotSupportedException e) { atomic = "AtomicMoveNotSupportedException"; }
        Files.move(tmp, WORK.resolve("moved.txt"), StandardCopyOption.REPLACE_EXISTING);
        System.out.println("⑧ " + Files.getFileStore(shm).type() + " → " + Files.getFileStore(WORK).type() + " 이동: ATOMIC_MOVE → " + atomic
                + " · 옵션 없이 move → \"" + Files.readString(WORK.resolve("moved.txt")) + "\" (안에서는 복사 후 삭제)");
    }

    // ⑨ 임시 파일
    static void tempFiles() throws IOException {
        Path t = Files.createTempFile("report", ".csv");
        String perm = PosixFilePermissions.toString(Files.getPosixFilePermissions(t));
        Path d = WORK.resolve("doc.tmp");
        try (OutputStream o = Files.newOutputStream(d, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.DELETE_ON_CLOSE)) {
            o.write(1);
            System.out.println("⑨ createTempFile → " + t.getParent() + "/" + t.getFileName().toString().replaceAll("\\d{6,}", "<숫자>") + " · 권한 " + perm
                    + " · DELETE_ON_CLOSE 파일: 쓰는 중 존재 " + Files.exists(d));
        }
        System.out.println("   닫은 뒤 존재 " + Files.exists(d) + " · 임시 파일은 자동으로 지워지지 않아요 → 지금 존재 " + Files.exists(t));
        Files.delete(t);
    }
}
