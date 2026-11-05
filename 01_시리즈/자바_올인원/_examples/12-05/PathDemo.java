import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * 12-05 File에서 Path·Files로 실습 ①~⑨ (리눅스·macOS 기준. ⑥은 POSIX 권한이 있는 파일 시스템에서)
 */
public class PathDemo {
    static final Path WORK = Path.of("data").toAbsolutePath();

    public static void main(String[] args) throws Exception {
        deleteTree(WORK);
        Files.createDirectories(WORK);
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) booleansVsExceptions();
        if (only.isEmpty() || only.contains("2")) pathOps();
        if (only.isEmpty() || only.contains("3")) traversal();
        if (only.isEmpty() || only.contains("4")) atomicCreate();
        if (only.isEmpty() || only.contains("5")) symlinks();
        if (only.isEmpty() || only.contains("6")) attributes();
        if (only.isEmpty() || only.contains("7")) zipFs();
        if (only.isEmpty() || only.contains("8")) jrtFs();
        if (only.isEmpty() || only.contains("9")) fileQuirks();
    }

    // ① 실패했을 때: File은 false, Files는 이유가 담긴 예외
    static void booleansVsExceptions() throws IOException {
        Path dir = WORK.resolve("full");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("x.txt"), "x");
        String[][] cases = {
                {"없는 파일 지우기", "missing.txt"},
                {"비어 있지 않은 폴더 지우기", "full"},
                {"없는 부모 아래 폴더 만들기", "no/such/dir"}};
        System.out.println("① 같은 실패, 다른 보고:");
        for (String[] c : cases) {
            Path p = WORK.resolve(c[1]);
            boolean byFile = c[0].contains("만들기") ? p.toFile().mkdir() : p.toFile().delete();
            String byFiles;
            try {
                if (c[0].contains("만들기")) Files.createDirectory(p); else Files.delete(p);
                byFiles = "성공";
            } catch (IOException e) { byFiles = e.getClass().getSimpleName() + ": " + rel(e.getMessage()); }
            System.out.printf("   %-20s File → %-5s · Files → %s%n", c[0], byFile, byFiles);
        }
    }

    // ② Path 연산은 문자열이 아니라 "이름 조각"으로
    static void pathOps() {
        Path base = Path.of("/srv/app/logs");
        System.out.println("② base = " + base + " · 이름 조각 " + base.getNameCount() + "개 · getFileName " + base.getFileName() + " · getParent " + base.getParent() + " · getRoot " + base.getRoot());
        System.out.println("   resolve(\"2026/10.log\") → " + base.resolve("2026/10.log") + " · resolve(\"/etc\") → " + base.resolve("/etc")
                + " · resolveSibling(\"conf\") → " + base.resolveSibling("conf"));
        System.out.println("   relativize(/srv/app/conf/a.yml) → " + base.relativize(Path.of("/srv/app/conf/a.yml"))
                + " · Path.of(\"/srv/./app/../app/logs/\").normalize() → " + Path.of("/srv/./app/../app/logs/").normalize()
                + " · subpath(1, 3) → " + base.subpath(1, 3));
        System.out.println("   Path.startsWith(\"/srv/ap\") " + base.startsWith("/srv/ap") + " · String.startsWith(\"/srv/ap\") " + base.toString().startsWith("/srv/ap")
                + " · Path.endsWith(\"app/logs\") " + base.endsWith("app/logs") + " · Path.of(\"a\").equals(Path.of(\"a/\")) " + Path.of("a").equals(Path.of("a/")));
    }

    // ③ 사용자가 준 이름으로 경로를 만들 때 — 폴더 밖으로 나가지 못하게
    static void traversal() {
        Path uploads = Path.of("/srv/uploads");
        System.out.println("③ 기준 폴더 " + uploads + " 에 사용자 입력을 resolve하면:");
        for (String in : new String[]{"photo.png", "../../etc/passwd", "a/../../uploads-old/x", "/etc/shadow", "./b/./c.txt"}) {
            Path naive = uploads.resolve(in);
            Path safe = uploads.resolve(in).normalize();
            boolean ok = safe.startsWith(uploads);
            System.out.printf("   %-24s → %-32s 정규화 %-28s 안쪽인가 %b%n", "\"" + in + "\"", naive, safe, ok);
        }
    }

    // ④ "없으면 만든다"를 여러 스레드가 동시에 — 확인 후 행동 vs 원자적 생성
    static void atomicCreate() throws Exception {
        int threads = 8, rounds = 200;
        int[] winners = new int[2];
        for (int mode = 0; mode < 2; mode++) {
            int racesWithMany = 0;
            for (int r = 0; r < rounds; r++) {
                Path lock = WORK.resolve("lock-" + mode + "-" + r);
                AtomicInteger won = new AtomicInteger();
                CountDownLatch go = new CountDownLatch(1);
                ExecutorService ex = Executors.newFixedThreadPool(threads);
                final int m = mode;
                for (int t = 0; t < threads; t++) ex.submit(() -> {
                    go.await();
                    if (m == 0) {
                        if (!Files.exists(lock)) { Files.writeString(lock, "mine"); won.incrementAndGet(); }   // 확인 후 행동
                    } else {
                        try { Files.createFile(lock); won.incrementAndGet(); } catch (FileAlreadyExistsException e) { }   // 원자적
                    }
                    return null;
                });
                go.countDown();
                ex.shutdown();
                ex.awaitTermination(10, TimeUnit.SECONDS);
                if (won.get() > 1) racesWithMany++;
            }
            winners[mode] = racesWithMany;
        }
        System.out.println("④ 8스레드가 동시에 \"잠금 파일이 없으면 만들기\" 200판: exists() 후 write → 이긴 스레드가 둘 이상인 판 " + winners[0]
                + " · Files.createFile → " + winners[1]);
        String second;
        try { Files.createFile(WORK.resolve("lock-1-0")); second = "만들어짐"; } catch (FileAlreadyExistsException e) { second = "FileAlreadyExistsException"; }
        System.out.println("   이미 있는 파일에 다시 createFile → " + second + " · File.createNewFile → " + WORK.resolve("lock-1-0").toFile().createNewFile());
    }

    // ⑤ 심볼릭 링크
    static void symlinks() throws IOException {
        Path real = WORK.resolve("real/config.yml");
        Files.createDirectories(real.getParent());
        Files.writeString(real, "port: 8080\n");
        Path link = WORK.resolve("current.yml");
        Files.createSymbolicLink(link, real);
        long followSize = Files.size(link);
        long linkSize = Files.readAttributes(link, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).size();
        System.out.println("⑤ current.yml → " + rel(Files.readSymbolicLink(link).toString()) + " · isSymbolicLink " + Files.isSymbolicLink(link)
                + " · isRegularFile " + Files.isRegularFile(link) + " (NOFOLLOW " + Files.isRegularFile(link, LinkOption.NOFOLLOW_LINKS) + ")");
        System.out.println("   size: 따라가면 " + followSize + " · 링크 자체 " + linkSize + " · toRealPath → " + rel(link.toRealPath().toString())
                + " · toAbsolutePath → " + rel(link.toAbsolutePath().toString()));
        Files.delete(link);
        System.out.println("   링크를 지운 뒤 원본 존재 " + Files.exists(real) + " · 끊어진 링크: exists " + brokenLinkExists() + " · notExists " + brokenLinkNotExists());
    }

    static boolean brokenLinkExists() throws IOException {
        Path l = WORK.resolve("broken");
        Files.deleteIfExists(l);
        Files.createSymbolicLink(l, WORK.resolve("nowhere"));
        return Files.exists(l);
    }

    static String brokenLinkNotExists() {
        Path l = WORK.resolve("broken");
        return Files.notExists(l) + " (NOFOLLOW로 보면 exists " + Files.exists(l, LinkOption.NOFOLLOW_LINKS) + ")";
    }

    // ⑥ 속성 읽기·쓰기
    static void attributes() throws IOException {
        Path f = WORK.resolve("secret.key");
        Files.writeString(f, "s3cr3t");
        PosixFileAttributes before = Files.readAttributes(f, PosixFileAttributes.class);
        Files.setPosixFilePermissions(f, PosixFilePermissions.fromString("rw-------"));
        PosixFileAttributes after = Files.readAttributes(f, PosixFileAttributes.class);
        Map<String, Object> bulk = Files.readAttributes(f, "posix:size,permissions,owner");
        System.out.println("⑥ 권한 " + PosixFilePermissions.toString(before.permissions()) + " → " + PosixFilePermissions.toString(after.permissions())
                + " · 소유자 " + after.owner() + " · 크기 " + after.size() + " · 일반 파일 " + after.isRegularFile()
                + "\n   readAttributes(\"posix:size,permissions,owner\") → " + new TreeMap<>(bulk).keySet() + " · 지원 뷰 " + new TreeSet<>(f.getFileSystem().supportedFileAttributeViews()));
    }

    // ⑦ zip 파일도 하나의 파일 시스템
    static void zipFs() throws IOException {
        Path zip = WORK.resolve("bundle.zip");
        try (FileSystem zfs = FileSystems.newFileSystem(zip, Map.of("create", "true"))) {
            Path docs = zfs.getPath("/docs");
            Files.createDirectories(docs);
            Files.writeString(docs.resolve("readme.txt"), "zip 안의 파일이에요", StandardCharsets.UTF_8);
            Files.copy(WORK.resolve("secret.key").getParent().resolve("full/x.txt"), zfs.getPath("/x.txt"));
        }
        List<String> names = new ArrayList<>();
        try (var zf = new java.util.zip.ZipFile(zip.toFile())) { zf.stream().forEach(e -> names.add(e.getName())); }
        String back;
        try (FileSystem zfs = FileSystems.newFileSystem(zip)) {
            back = Files.readString(zfs.getPath("/docs/readme.txt"));
            System.out.println("⑦ Files API로 만든 zip " + Files.size(zip) + "바이트 · 항목 " + names + " · 다시 읽기 \"" + back + "\" · 경로 클래스 "
                    + zfs.getPath("/x.txt").getClass().getSimpleName());
        }
    }

    // ⑧ JDK 자신도 파일 시스템(jrt:/)으로 열어 볼 수 있어요
    static void jrtFs() throws IOException {
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        long modules;
        try (Stream<Path> s = Files.list(jrt.getPath("/modules"))) { modules = s.count(); }
        Path str = jrt.getPath("/modules/java.base/java/lang/String.class");
        System.out.println("⑧ jrt:/ — 모듈 " + modules + "개 · " + str + " " + Files.size(str) + "바이트 · 첫 4바이트 "
                + HexFormat.of().formatHex(Arrays.copyOf(Files.readAllBytes(str), 4)).toUpperCase());
    }

    // ⑨ File의 오래된 버릇들
    static void fileQuirks() throws IOException {
        File missingDir = WORK.resolve("no-such-dir").toFile();
        String filesList;
        try (Stream<Path> s = Files.list(missingDir.toPath())) { filesList = s.count() + "개"; }
        catch (IOException e) { filesList = e.getClass().getSimpleName(); }
        File a = new File("data/../data/x"), b = new File("data/x");
        System.out.println("⑨ 없는 폴더 listFiles() → " + Arrays.toString(missingDir.listFiles()) + " (null!) · Files.list → " + filesList);
        System.out.println("   new File(\"data/../data/x\").equals(new File(\"data/x\")) " + a.equals(b) + " · getCanonicalFile로 비교 "
                + a.getCanonicalFile().equals(b.getCanonicalFile()) + " · lastModified(없는 파일) → " + new File("nope").lastModified()
                + " · length(없는 파일) → " + new File("nope").length());
    }

    static String rel(String s) { return s == null ? null : s.replace(WORK.toString(), "data"); }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
