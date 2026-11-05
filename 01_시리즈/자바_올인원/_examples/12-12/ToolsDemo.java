import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.zip.*;
import static java.nio.file.StandardWatchEventKinds.*;

/**
 * 12-12 WatchService · 압축 · Properties · 리소스 로딩 실습 ①~⑫ (리눅스 기준)
 */
public class ToolsDemo {
    static final Path DATA = Path.of("data");

    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        Files.createDirectories(DATA);
        if (only.isEmpty() || only.contains("1")) watchBasics();
        if (only.isEmpty() || only.contains("2")) watchOverflow();
        if (only.isEmpty() || only.contains("3")) watchInstances();
        if (only.isEmpty() || only.contains("4")) gzipLevels();
        if (only.isEmpty() || only.contains("5")) gzipNotFinished();
        if (only.isEmpty() || only.contains("6")) zipSlip();
        if (only.isEmpty() || only.contains("7")) zipBomb();
        if (only.isEmpty() || only.contains("8")) zipLookup();
        if (only.isEmpty() || only.contains("9")) propsEncoding();
        if (only.isEmpty() || only.contains("10")) propsTraps();
        if (only.isEmpty() || only.contains("11")) resources();
    }

    // ── WatchService ────────────────────────────────────────────────────
    static Path fresh(String name) throws IOException {
        Path d = DATA.resolve(name);
        if (Files.exists(d)) try (var s = Files.walk(d)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        return Files.createDirectories(d);
    }

    static String drain(WatchService ws, long waitMs) throws InterruptedException {
        List<String> out = new ArrayList<>();
        WatchKey k;
        while ((k = ws.poll(waitMs, java.util.concurrent.TimeUnit.MILLISECONDS)) != null) {
            for (WatchEvent<?> e : k.pollEvents())
                out.add(e.kind().name().replace("ENTRY_", "") + " " + e.context() + (e.count() > 1 ? "×" + e.count() : ""));
            k.reset();
        }
        return out.isEmpty() ? "(없음)" : String.join(", ", out);
    }

    // ① 기본 이벤트, 원자적 저장, 하위 폴더, reset을 잊으면
    static void watchBasics() throws Exception {
        Path dir = fresh("watch");
        try (WatchService ws = FileSystems.getDefault().newWatchService()) {
            dir.register(ws, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE);
            Path a = dir.resolve("a.txt");
            long t = System.nanoTime();
            Files.writeString(a, "hello");
            WatchKey first = ws.take();
            double ms = (System.nanoTime() - t) / 1e6;
            List<String> ev = new ArrayList<>();
            for (WatchEvent<?> e : first.pollEvents()) ev.add(e.kind().name().replace("ENTRY_", "") + " " + e.context() + (e.count() > 1 ? "×" + e.count() : ""));
            first.reset();
            String more = drain(ws, 100);
            if (!more.equals("(없음)")) ev.add(more);
            System.out.printf("① Files.writeString(a.txt) → %s  (첫 이벤트까지 %.2f ms)%n", String.join(", ", ev), ms);
            for (int i = 0; i < 100; i++) Files.writeString(a, "x" + i, StandardOpenOption.APPEND);
            System.out.println("   덧붙이기 100번 → " + drain(ws, 200));
            Path tmp = dir.resolve("a.txt.tmp");
            Files.writeString(tmp, "new content");
            Files.move(tmp, a, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("   임시 파일에 쓰고 원자적 이동(편집기식 저장) → " + drain(ws, 200));
            Path sub = Files.createDirectory(dir.resolve("sub"));
            System.out.println("   하위 폴더 만들기 → " + drain(ws, 200));
            Files.writeString(sub.resolve("deep.txt"), "x");
            System.out.println("   하위 폴더 안에 파일 만들기 → " + drain(ws, 300) + "  (하위 폴더는 감시하지 않아요)");
            // reset을 잊으면
            Files.writeString(dir.resolve("b.txt"), "b");
            WatchKey k = ws.poll(1, java.util.concurrent.TimeUnit.SECONDS);
            k.pollEvents();                                          // 처리만 하고 reset은 안 함
            Files.writeString(dir.resolve("c.txt"), "c");
            WatchKey again = ws.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS);
            System.out.print("   reset()을 빼먹고 c.txt 만들기 → 0.5초 동안 키 " + (again == null ? "안 옴" : "옴"));
            k.reset();
            System.out.println(" · reset() 하자마자 → " + drain(ws, 200));
            Files.delete(a);
            System.out.println("   a.txt 지우기 → " + drain(ws, 200));
        }
    }

    // ② 한 번에 많이 바뀌면 — OVERFLOW
    static void watchOverflow() throws Exception {
        Path dir = fresh("watch-many");
        try (WatchService ws = FileSystems.getDefault().newWatchService()) {
            dir.register(ws, ENTRY_CREATE);
            for (int i = 0; i < 2000; i++) Files.createFile(dir.resolve("f" + i));
            Thread.sleep(300);
            WatchKey k = ws.take();
            int creates = 0, overflow = 0, overflowCount = 0;
            for (WatchEvent<?> e : k.pollEvents()) { if (e.kind() == OVERFLOW) { overflow++; overflowCount += e.count(); } else creates++; }
            k.reset();
            System.out.printf("② 파일 2,000개를 한꺼번에 만든 뒤 꺼내기 → CREATE %d개 + OVERFLOW %d개(count %d) — 쌓여 있던 CREATE 512개도 버려짐%n", creates, overflow, overflowCount);
        }
    }

    // ③ WatchService 하나 = inotify 인스턴스 하나 — 몇 개까지?
    static void watchInstances() throws Exception {
        List<WatchService> open = new ArrayList<>();
        String err = "";
        int threads0 = java.lang.management.ManagementFactory.getThreadMXBean().getThreadCount();
        try {
            for (int i = 0; i < 10_000; i++) open.add(FileSystems.getDefault().newWatchService());
        } catch (IOException e) { err = e.getMessage(); }
        int threads = java.lang.management.ManagementFactory.getThreadMXBean().getThreadCount() - threads0;
        Path proc = Path.of("/proc/sys/fs/inotify/max_user_instances");
        System.out.println("③ newWatchService()를 닫지 않고 계속 만들기 → " + open.size() + "개까지 성공, 다음에 IOException: " + err);
        System.out.println("   그동안 늘어난 스레드 " + threads + "개 · max_user_instances: readAllLines → " + Files.readAllLines(proc) + ", readString → \"" + Files.readString(proc).trim() + "\" (?!)");
        for (WatchService w : open) w.close();
    }

    // ── 압축 ────────────────────────────────────────────────────────────
    static byte[] logText(int size) {
        StringBuilder sb = new StringBuilder(size + 200);
        String[] lv = {"INFO ", "INFO ", "INFO ", "WARN ", "DEBUG"};
        for (int i = 0; sb.length() < size; i++)
            sb.append("2026-10-23T12:").append(10 + i / 60000 % 50).append(':').append(10 + i / 1000 % 50).append('.').append(100 + i % 900)
              .append(' ').append(lv[i % 5]).append(" [worker-").append(i % 8).append("] order ").append(100000 + i * 7 % 900000)
              .append(" processed in ").append(i * 31 % 97).append(" ms\n");
        return Arrays.copyOf(sb.toString().getBytes(StandardCharsets.US_ASCII), size);
    }

    static byte[] noise(int size) {                       // xorshift64 — 압축이 안 되는 바이트
        byte[] b = new byte[size];
        long x = 0x9E3779B97F4A7C15L;
        for (int i = 0; i < size; i += 8) {
            x ^= x << 13; x ^= x >>> 7; x ^= x << 17;
            for (int j = 0; j < 8 && i + j < size; j++) b[i + j] = (byte) (x >>> (j * 8));
        }
        return b;
    }

    static byte[] gzip(byte[] in, int level) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(bos, 65536) {{ def.setLevel(level); }}) { gz.write(in); }
        return bos.toByteArray();
    }

    // ④ 무엇을 얼마나 줄이나 — 레벨별
    static void gzipLevels() throws Exception {
        int size = 16 << 20;
        Map<String, byte[]> inputs = new LinkedHashMap<>();
        inputs.put("로그 텍스트", logText(size));
        inputs.put("무작위 바이트", noise(size));
        System.out.println("④ 16 MiB를 GZIP으로 (레벨: 1=BEST_SPEED, 6=기본, 9=BEST_COMPRESSION)");
        for (var in : inputs.entrySet()) {
            StringBuilder line = new StringBuilder(String.format("   %-8s", in.getKey()));
            for (int level : new int[]{1, 6, 9}) {
                gzip(in.getValue(), level);                                   // 데우기
                long t = System.nanoTime();
                byte[] out = gzip(in.getValue(), level);
                long ms = (System.nanoTime() - t) / 1_000_000;
                line.append(String.format(" · 레벨 %d: %,d바이트(%.1f%%) %d ms", level, out.length, 100.0 * out.length / size, ms));
            }
            System.out.println(line);
        }
        byte[] gz = gzip(inputs.get("로그 텍스트"), 6);
        long t = System.nanoTime();
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(gz), 65536)) { in.transferTo(OutputStream.nullOutputStream()); }
        System.out.printf("   풀기(로그 텍스트, 레벨 6): %d ms%n", (System.nanoTime() - t) / 1_000_000);
    }

    // ⑤ finish/close를 잊으면
    static void gzipNotFinished() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        GZIPOutputStream gz = new GZIPOutputStream(bos);
        gz.write(logText(100_000));
        gz.flush();                                                     // flush만 하고 close/finish는 안 함
        byte[] broken = bos.toByteArray();
        String result;
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(broken))) {
            result = in.readAllBytes().length + "바이트 읽음";
        } catch (IOException e) { result = e.getClass().getSimpleName() + ": " + e.getMessage(); }
        gz.close();
        byte[] ok = bos.toByteArray();
        System.out.printf("⑤ flush()만 한 GZIP %,d바이트 → %s · close() 뒤 %,d바이트 → 정상%n", broken.length, result, ok.length);
    }

    // ⑥ Zip Slip — 항목 이름에 ../가 들어 있으면
    static void zipSlip() throws Exception {
        Path base = fresh("zipslip");
        Path zip = base.resolve("upload.zip");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String name : new String[]{"docs/ok.txt", "../escaped.txt"}) {
                z.putNextEntry(new ZipEntry(name));
                z.write(("I am " + name).getBytes());
                z.closeEntry();
            }
        }
        Path target = Files.createDirectories(base.resolve("out"));
        List<String> naive = new ArrayList<>(), safe = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {     // 순진한 풀기
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                Path p = target.resolve(e.getName());
                Files.createDirectories(p.getParent());
                Files.copy(in, p, StandardCopyOption.REPLACE_EXISTING);
                naive.add(e.getName() + " → " + base.relativize(p.normalize()));
            }
        }
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {     // 안전한 풀기
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                Path p = target.resolve(e.getName()).normalize();
                if (!p.startsWith(target.normalize())) { safe.add(e.getName() + " → 거부"); continue; }
                safe.add(e.getName() + " → 허용");
            }
        }
        System.out.println("⑥ 순진하게 풀기: " + naive + " · out 밖의 escaped.txt 존재 " + Files.exists(base.resolve("escaped.txt")));
        System.out.println("   normalize + startsWith 검사: " + safe);
    }

    // ⑦ 압축 폭탄 — 풀린 크기를 세며 제한
    static void zipBomb() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] zeros = new byte[1 << 20];
        try (GZIPOutputStream gz = new GZIPOutputStream(bos)) { for (int i = 0; i < 1024; i++) gz.write(zeros); }
        byte[] bomb = bos.toByteArray();
        long limit = 64L << 20, total = 0;
        String verdict = "끝까지 풀림";
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(bomb))) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) != -1; ) {
                total += n;
                if (total > limit) { verdict = "64 MiB 넘어서 중단"; break; }
            }
        }
        System.out.printf("⑦ 0으로 된 1 GiB → GZIP %,d바이트 (%.0f배) · 풀면서 크기를 세기: %s (%,d바이트에서)%n",
                bomb.length, (1024.0 * (1 << 20)) / bomb.length, verdict, total);
    }

    // ⑧ ZipFile(중앙 디렉터리) vs ZipInputStream(앞에서부터 훑기)
    static void zipLookup() throws Exception {
        Path zip = DATA.resolve("many.zip");
        if (!Files.exists(zip)) {
            try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(zip)))) {
                byte[] body = logText(2000);
                for (int i = 0; i < 10_000; i++) { z.putNextEntry(new ZipEntry("e/" + i + ".log")); z.write(body); z.closeEntry(); }
            }
        }
        String want = "e/9999.log";
        for (int round = 0; round < 2; round++) {
            long t = System.nanoTime();
            int len1;
            try (ZipFile zf = new ZipFile(zip.toFile())) { len1 = zf.getInputStream(zf.getEntry(want)).readAllBytes().length; }
            double a = (System.nanoTime() - t) / 1e6;
            t = System.nanoTime();
            int len2 = -1, scanned = 0;
            try (ZipInputStream zin = new ZipInputStream(new BufferedInputStream(Files.newInputStream(zip)))) {
                for (ZipEntry e; (e = zin.getNextEntry()) != null; ) { scanned++; if (e.getName().equals(want)) { len2 = zin.readAllBytes().length; break; } }
            }
            double b = (System.nanoTime() - t) / 1e6;
            if (round == 1) System.out.printf("⑧ 항목 10,000개 ZIP(%,d바이트)에서 마지막 항목 읽기: ZipFile %.1f ms · ZipInputStream %.1f ms (항목 %,d개를 훑음) · 읽은 크기 %d / %d%n",
                    Files.size(zip), a, b, scanned, len1, len2);
        }
    }

    // ── Properties ──────────────────────────────────────────────────────
    // ⑨ 한글 값 — InputStream으로 읽으면 ISO-8859-1
    static void propsEncoding() throws Exception {
        Path f = DATA.resolve("app.properties");
        Files.writeString(f, "greeting=안녕하세요\nname = 자바 공장\n", StandardCharsets.UTF_8);
        Properties p1 = new Properties(), p2 = new Properties();
        try (InputStream in = Files.newInputStream(f)) { p1.load(in); }
        try (Reader r = Files.newBufferedReader(f)) { p2.load(r); }
        System.out.println("⑨ UTF-8 파일을 load(InputStream) → greeting=" + p1.getProperty("greeting") + " · load(Reader) → greeting=" + p2.getProperty("greeting"));
        StringWriter sw = new StringWriter();
        p2.setProperty("a.first", "1");
        p2.store(sw, "설정");
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        p2.store(bos, null);
        System.out.println("   store(Writer) →  " + sw.toString().replace("\n", " ⏎ "));
        System.out.println("   store(OutputStream) → " + bos.toString(StandardCharsets.ISO_8859_1).replace("\n", " ⏎ "));
    }

    // ⑩ Properties의 함정들
    static void propsTraps() throws Exception {
        Properties p = new Properties();
        p.load(new StringReader("dir=C:\\temp\\new\nname=kim   \nlong=첫 줄 \\\n      이어지는 줄\nurl=http\\://example.com\n"));
        String dir = p.getProperty("dir");
        System.out.println("⑩ dir=C:\\temp\\new → \"" + dir.replace("\t", "<TAB>").replace("\n", "<LF>") + "\" (길이 " + dir.length() + ")"
                + " · name=\"" + p.getProperty("name") + "\" (뒤 공백 유지) · long=\"" + p.getProperty("long") + "\" · url=" + p.getProperty("url"));
        p.put("port", 8080);                                          // Hashtable 메서드로 문자열이 아닌 값
        System.out.println("   put(\"port\", 8080) → getProperty(\"port\") = " + p.getProperty("port") + " · get(\"port\") = " + p.get("port"));
        Properties defaults = new Properties();
        defaults.setProperty("timeout", "30");
        Properties withDefaults = new Properties(defaults);
        System.out.println("   기본값 Properties: getProperty(\"timeout\") = " + withDefaults.getProperty("timeout") + " · get(\"timeout\") = " + withDefaults.get("timeout")
                + " · size() = " + withDefaults.size() + " · stringPropertyNames() = " + withDefaults.stringPropertyNames());
    }

    // ── 리소스 로딩 ─────────────────────────────────────────────────────
    // ⑪ JAR 안의 리소스
    static void resources() throws Exception {
        Path dir = fresh("res").resolve("my app");
        Files.createDirectories(dir);
        Path jar = dir.resolve("app.jar");
        try (JarOutputStream j = new JarOutputStream(Files.newOutputStream(jar))) {
            j.putNextEntry(new JarEntry("app/Anchor.class"));
            j.write(Files.readAllBytes(Path.of("out", "app", "Anchor.class")));
            j.putNextEntry(new JarEntry("app/config.properties"));
            j.write("mode=jar\n".getBytes());
            j.putNextEntry(new JarEntry("banner.txt"));
            j.write("hello from root\n".getBytes());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{jar.toUri().toURL()}, null)) {
            Class<?> anchor = cl.loadClass("app.Anchor");
            System.out.println("⑪ JAR 안의 리소스 찾기 (클래스 app.Anchor 기준)");
            System.out.println("   Anchor.class.getResource(\"config.properties\")  → " + shortUrl(anchor.getResource("config.properties")));
            System.out.println("   Anchor.class.getResource(\"/banner.txt\")        → " + shortUrl(anchor.getResource("/banner.txt")));
            System.out.println("   Anchor.class.getResource(\"banner.txt\")         → " + shortUrl(anchor.getResource("banner.txt")));
            System.out.println("   loader.getResource(\"app/config.properties\")    → " + shortUrl(cl.getResource("app/config.properties")));
            System.out.println("   loader.getResource(\"/app/config.properties\")   → " + shortUrl(cl.getResource("/app/config.properties")));
            URL u = anchor.getResource("config.properties");
            System.out.println("   new File(url.getFile()).exists() → " + new File(u.getFile()).exists() + "  (getFile() = …" + u.getFile().substring(u.getFile().indexOf("res/")) + ")");
            try { Path.of(u.toURI()); System.out.println("   Path.of(url.toURI()) → 성공"); }
            catch (Exception e) { System.out.println("   Path.of(url.toURI()) → " + e.getClass().getSimpleName()); }
            try (FileSystem zfs = FileSystems.newFileSystem(u.toURI(), Map.of())) {
                System.out.println("   FileSystems.newFileSystem(uri) 뒤 Path.of(uri) → " + Files.readString(Path.of(u.toURI())).trim());
            }
            try (InputStream in = anchor.getResourceAsStream("config.properties")) {
                System.out.println("   getResourceAsStream(\"config.properties\") → " + new String(in.readAllBytes()).trim() + "  ← 어디서든 동작");
            }
        }
    }

    static String shortUrl(URL u) {
        if (u == null) return "null";
        String s = u.toString();
        int i = s.indexOf("res/");
        return s.substring(0, s.indexOf(':', 4) + 1) + "…" + s.substring(i);
    }
}
