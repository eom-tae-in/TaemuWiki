import java.io.*;
import java.lang.management.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * 16-16 힙 덤프 분석 — 덤프 뜨기(jcmd GC.heap_dump의 live·-all·-gz·-parallel), 그리고 MAT이 하는 일을 직접:
 * HPROF 파일을 읽어 클래스 히스토그램, GC 루트, 지배자 트리(dominator tree), retained size, GC 루트까지의 경로를 계산해요.
 *   javac -d out HeapDumpDemo.java && java -Xmx2g -Dstdout.encoding=UTF-8 -cp out HeapDumpDemo
 */
public class HeapDumpDemo {
    static final Path DIR = Path.of(System.getProperty("java.io.tmpdir"), "heapdumpdemo");
    static String bin(String t) { return Path.of(System.getProperty("java.home"), "bin", t).toString(); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("app")) { LeakApp.main(); return; }
        if (a.length > 0 && a[0].equals("parse")) { analyze(Path.of(a[1])); return; }
        Files.createDirectories(DIR);
        Process app = new ProcessBuilder(bin("java"), "-Xmx512m", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "HeapDumpDemo", "app")
                .redirectErrorStream(true).start();
        BufferedReader r = new BufferedReader(new InputStreamReader(app.getInputStream(), "UTF-8"));
        String l;
        while ((l = r.readLine()) != null && !l.startsWith("READY")) if (!l.startsWith("Picked")) System.out.println("   [app] " + l);
        String pid = String.valueOf(app.pid());

        System.out.println("① 덤프 뜨기 — 같은 프로세스에 jcmd GC.heap_dump 옵션별로");
        dump(pid, "all.hprof", List.of("-all"));                 // 먼저: 기본 덤프는 전체 GC를 해서 쓰레기를 치워 버려요
        Path live = dump(pid, "live.hprof", List.of());
        dump(pid, "gz.hprof.gz", List.of("-gz=1"));
        dump(pid, "par.hprof", List.of("-parallel=2"));
        List<String> histo = exec(bin("jcmd"), pid, "GC.class_histogram");
        System.out.println("   jcmd GC.class_histogram 상위 4줄(비교용):");
        histo.stream().filter(x -> x.trim().matches("^\\d+:\\s+\\d+.*")).limit(4).forEach(x -> System.out.println("     " + x.trim()));
        app.destroy();
        app.waitFor();

        analyze(live);
        System.out.println("⑦ gzip 덤프를 풀어 다시 읽으면 (live 덤프 직후에 뜬 것이라 개수가 거의 같아요)");
        Path unz = DIR.resolve("gz-unpacked.hprof");
        try (InputStream in = new GZIPInputStream(Files.newInputStream(DIR.resolve("gz.hprof.gz")))) { Files.copy(in, unz, StandardCopyOption.REPLACE_EXISTING); }
        Heap h = Heap.load(unz);
        System.out.printf("   객체 %,d개 · 클래스 %,d개 · 루트 기록 %,d개%n", h.n - h.classCount, h.classCount, h.rootCount);
        for (String f : List.of("live.hprof", "all.hprof", "gz.hprof.gz", "par.hprof", "gz-unpacked.hprof")) Files.deleteIfExists(DIR.resolve(f));
    }

    static List<String> exec(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(x -> !x.startsWith("Picked")).toList();
        p.waitFor();
        return out;
    }
    static Path dump(String pid, String name, List<String> opts) throws Exception {
        Path f = DIR.resolve(name);
        Files.deleteIfExists(f);
        List<String> cmd = new ArrayList<>(List.of(bin("jcmd"), pid, "GC.heap_dump"));
        cmd.addAll(opts);
        cmd.add(f.toString());
        long s = System.nanoTime();
        List<String> out = exec(cmd.toArray(String[]::new));
        double wall = (System.nanoTime() - s) / 1e6;
        String msg = out.stream().filter(x -> x.contains("Heap dump file created")).findFirst().orElse(String.join(" ", out));
        System.out.printf("   %-14s 파일 %6.1f MiB · jcmd 왕복 %5.0f ms · %s%n", opts.isEmpty() ? "(기본=live)" : String.join(" ", opts), Files.size(f) / 1048576.0, wall,
                msg.replaceAll(".*Heap dump file created ", "").trim());
        return f;
    }

    // ===================================================================================
    // 분석 대상 애플리케이션: 세션 캐시 누수 + 정상적인 큰 버퍼 + 스레드 지역 변수 + 쓰레기
    // ===================================================================================
    static final class LeakApp {
        static final Map<Long, Session> CACHE = new HashMap<>();          // 누수: 세션을 넣기만 함
        static final List<byte[]> BUFFERS = new ArrayList<>();           // 정상: 미리 잡아 둔 I/O 버퍼
        static volatile Object sink;

        static final class Config { final byte[] table = new byte[1 << 20]; }          // 모든 세션이 함께 가리킴
        static final class Session {
            final long id; final String user; final byte[] payload; final Config config;
            Session(long id, Config c, java.util.SplittableRandom r) { this.id = id; this.user = "user-" + id; this.payload = new byte[2048]; r.nextBytes(payload); this.config = c; }
        }

        static void fill() {                                          // 지역 변수 shared가 main의 스택에 남지 않게 따로
            Config shared = new Config();
            java.util.SplittableRandom r = new java.util.SplittableRandom(42);
            for (long i = 0; i < 20_000; i++) CACHE.put(i, new Session(i, shared, r));   // 세션 내용은 압축이 잘 안 되는 바이트
            for (int i = 0; i < 30; i++) BUFFERS.add(new byte[1 << 20]);                  // 버퍼는 0으로 찬 채
        }
        static void main() throws Exception {
            fill();
            Thread worker = new Thread(() -> {
                byte[] scratch = new byte[8 << 20];                         // 스레드 스택의 지역 변수가 붙잡음
                try { Thread.sleep(600_000); } catch (InterruptedException e) {}
                sink = scratch;
            }, "report-worker");
            worker.setDaemon(true);
            worker.start();
            for (int i = 0; i < 50; i++) sink = new byte[1 << 20];       // 덤프 직전 쓰레기 50 MiB
            sink = null;
            Thread.sleep(300);
            System.out.println("READY");
            Thread.sleep(600_000);
        }
    }

    // ===================================================================================
    // HPROF 읽기 — 객체 그래프 만들기
    // ===================================================================================
    static final class Heap {
        int idSize;
        int n;                     // 노드 수(클래스 + 인스턴스 + 배열)
        int classCount, rootCount;
        long[] ids = new long[1 << 16];
        int[] classOf = new int[1 << 16];     // 노드의 클래스(노드 번호), 클래스 노드는 -1
        long[] shallow = new long[1 << 16];
        String[] arrayType = new String[1 << 16];
        HashMap<Long, Integer> index = new HashMap<>();
        Map<Long, String> strings = new HashMap<>();
        Map<Long, String> classNames = new HashMap<>();   // 클래스 객체 id → 이름
        Map<Integer, ClassInfo> classes = new HashMap<>(); // 클래스 노드 → 정보
        // 간선(필드 이름 포함)
        IntList from = new IntList(), to = new IntList();
        List<String> edgeName = new ArrayList<>();
        Map<Integer, String> rootType = new HashMap<>();
        Map<Long, String> threadNames = new HashMap<>();

        record Field(String name, int type) {}
        static final class ClassInfo { long id, superId; String name; List<Field> fields = new ArrayList<>(); long instSize; List<long[]> staticRefs = new ArrayList<>(); List<String> staticNames = new ArrayList<>(); }

        int node(long id) {
            Integer k = index.get(id);
            if (k != null) return k;
            if (n == ids.length) {
                ids = Arrays.copyOf(ids, n * 2); classOf = Arrays.copyOf(classOf, n * 2); shallow = Arrays.copyOf(shallow, n * 2); arrayType = Arrays.copyOf(arrayType, n * 2);
            }
            ids[n] = id;
            classOf[n] = -2;
            index.put(id, n);
            return n++;
        }
        static int typeSize(int t, int id) { return switch (t) { case 2 -> id; case 4, 8 -> 1; case 5, 9 -> 2; case 6, 10 -> 4; case 7, 11 -> 8; default -> throw new IllegalStateException("type " + t); }; }
        static int heapRefSize = 4;   // 압축 참조(기본) 기준으로 힙 크기를 근사
        static int heapTypeSize(int t) { return t == 2 ? heapRefSize : typeSize(t, 8); }
        static long align(long x) { return (x + 7) & ~7L; }

        static Heap load(Path f) throws IOException {
            Heap h = new Heap();
            ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(f));
            while (b.get() != 0) { }
            h.idSize = b.getInt();
            b.getLong();
            List<int[]> instanceAt = new ArrayList<>();   // 2단계에서 읽을 인스턴스 위치
            while (b.hasRemaining()) {
                int tag = b.get() & 0xFF; b.getInt(); int len = b.getInt();
                int end = b.position() + len;
                switch (tag) {
                    case 0x01 -> { long sid = h.id(b); byte[] s = new byte[len - h.idSize]; b.get(s); h.strings.put(sid, new String(s, java.nio.charset.StandardCharsets.UTF_8)); }
                    case 0x02 -> { b.getInt(); long cid = h.id(b); b.getInt(); long nid = h.id(b); h.classNames.put(cid, h.strings.getOrDefault(nid, "?").replace('/', '.')); }
                    case 0x0C, 0x1C -> h.segment(b, end, instanceAt);
                    default -> { }
                }
                b.position(end);
            }
            // 클래스별 필드 목록(상속 포함, 자식 → 부모 순서)
            for (var e : h.classes.entrySet()) e.getValue().name = h.classNames.getOrDefault(e.getValue().id, "?");
            // 2단계: 인스턴스 필드에서 참조 간선 만들기
            for (int[] at : instanceAt) h.instance(b, at[0], at[1]);
            // 클래스의 static 참조 간선
            for (var e : h.classes.entrySet()) {
                ClassInfo ci = e.getValue();
                for (int k = 0; k < ci.staticRefs.size(); k++) {
                    long target = ci.staticRefs.get(k)[0];
                    Integer t = h.index.get(target);
                    if (t != null) h.edge(e.getKey(), t, "static " + ci.staticNames.get(k));
                }
            }
            for (int i = 0; i < h.n; i++) if (h.classOf[i] == -1) { h.classCount++; }
            return h;
        }
        long id(ByteBuffer b) { return idSize == 8 ? b.getLong() : b.getInt() & 0xFFFFFFFFL; }
        void edge(int f, int t, String name) { from.add(f); to.add(t); edgeName.add(name); }
        void root(int k, String type) { rootType.putIfAbsent(k, type); rootCount++; }

        void segment(ByteBuffer b, int end, List<int[]> instanceAt) {
            while (b.position() < end) {
                int st = b.get() & 0xFF;
                switch (st) {
                    case 0xFF -> root(node(id(b)), "알 수 없음");
                    case 0x01 -> { root(node(id(b)), "JNI 전역"); id(b); }
                    case 0x02 -> { root(node(id(b)), "JNI 지역"); b.getInt(); b.getInt(); }
                    case 0x03 -> { long o = id(b); int ts = b.getInt(); b.getInt(); root(node(o), "자바 스택 프레임#" + ts); }
                    case 0x04 -> { root(node(id(b)), "네이티브 스택"); b.getInt(); }
                    case 0x05 -> root(node(id(b)), "시스템 클래스");
                    case 0x06 -> { root(node(id(b)), "스레드 블록"); b.getInt(); }
                    case 0x07 -> root(node(id(b)), "모니터 사용 중");
                    case 0x08 -> { long o = id(b); int ts = b.getInt(); b.getInt(); root(node(o), "스레드 객체#" + ts); }
                    case 0x20 -> classDump(b);
                    case 0x21 -> {
                        int start = b.position();
                        long o = id(b); b.getInt(); long cls = id(b); int nb = b.getInt();
                        int k = node(o);
                        classOf[k] = node(cls);
                        instanceAt.add(new int[] { start, k });
                        b.position(b.position() + nb);
                    }
                    case 0x22 -> {
                        long o = id(b); b.getInt(); int len = b.getInt(); long acls = id(b);
                        int k = node(o);
                        classOf[k] = node(acls);
                        shallow[k] = align(16 + (long) len * heapRefSize);
                        for (int i = 0; i < len; i++) { long t = id(b); if (t != 0) edge(k, node(t), "[" + i + "]"); }
                    }
                    case 0x23 -> {
                        long o = id(b); b.getInt(); int len = b.getInt(); int et = b.get();
                        int k = node(o);
                        classOf[k] = -3;
                        arrayType[k] = switch (et) { case 4 -> "boolean[]"; case 5 -> "char[]"; case 6 -> "float[]"; case 7 -> "double[]"; case 8 -> "byte[]"; case 9 -> "short[]"; case 10 -> "int[]"; case 11 -> "long[]"; default -> "?[]"; };
                        shallow[k] = align(16 + (long) len * typeSize(et, idSize));
                        b.position(b.position() + len * typeSize(et, idSize));
                    }
                    default -> throw new IllegalStateException(String.format("알 수 없는 하위 기록 0x%02x @%d", st, b.position()));
                }
            }
        }
        void classDump(ByteBuffer b) {
            ClassInfo ci = new ClassInfo();
            ci.id = id(b); b.getInt(); ci.superId = id(b);
            for (int i = 0; i < 5; i++) id(b);   // loader, signers, protection domain, reserved×2
            ci.instSize = b.getInt();
            int cp = b.getShort() & 0xFFFF;
            for (int i = 0; i < cp; i++) { b.getShort(); int t = b.get(); b.position(b.position() + typeSize(t, idSize)); }
            int sf = b.getShort() & 0xFFFF;
            for (int i = 0; i < sf; i++) {
                long nm = id(b); int t = b.get();
                if (t == 2) { long v = id(b); if (v != 0) { ci.staticRefs.add(new long[] { v }); ci.staticNames.add(strings.getOrDefault(nm, "?")); } }
                else b.position(b.position() + typeSize(t, idSize));
            }
            int inf = b.getShort() & 0xFFFF;
            for (int i = 0; i < inf; i++) { long nm = id(b); int t = b.get(); ci.fields.add(new Field(strings.getOrDefault(nm, "?"), t)); }
            int k = node(ci.id);
            classOf[k] = -1;
            classes.put(k, ci);
        }
        List<Field> allFields(int clsNode) {
            List<Field> out = new ArrayList<>();
            ClassInfo c = classes.get(clsNode);
            while (c != null) { out.addAll(c.fields); Integer s = index.get(c.superId); c = s == null ? null : classes.get(s); }
            return out;
        }
        final Map<Integer, List<Field>> fieldCache = new HashMap<>();
        final Map<Integer, Long> sizeCache = new HashMap<>();
        void instance(ByteBuffer b, int pos, int k) {
            b.position(pos);
            id(b); b.getInt(); id(b); b.getInt();
            int cls = classOf[k];
            List<Field> fs = fieldCache.computeIfAbsent(cls, this::allFields);
            shallow[k] = sizeCache.computeIfAbsent(cls, c -> align(12 + fs.stream().mapToLong(f -> heapTypeSize(f.type())).sum()));
            for (Field f : fs) {
                if (f.type() == 2) { long t = id(b); if (t != 0) edge(k, node(t), f.name()); }
                else b.position(b.position() + typeSize(f.type(), idSize));
            }
        }
        String name(int k) {
            if (classOf[k] == -1) return "class " + classes.get(k).name;
            if (classOf[k] == -3) return arrayType[k];
            if (classOf[k] < 0) return "?";
            ClassInfo c = classes.get(classOf[k]);
            String nm = c == null ? "?" : c.name;
            if (nm.startsWith("[L") && nm.endsWith(";")) return nm.substring(2, nm.length() - 1) + "[]";
            return nm;
        }
    }

    static final class IntList {
        int[] a = new int[1 << 16]; int size;
        void add(int v) { if (size == a.length) a = Arrays.copyOf(a, size * 2); a[size++] = v; }
    }

    // ===================================================================================
    // 분석: 히스토그램 · 루트 · 지배자 트리 · retained size · 루트까지의 경로
    // ===================================================================================
    static void analyze(Path f) throws Exception {
        long s = System.nanoTime();
        Heap h = Heap.load(f);
        int N = h.n + 1, ROOT = h.n;                      // 가상 루트 = 마지막 노드
        // 인접 리스트(CSR)
        int E = h.from.size;
        int[] outStart = new int[N + 1], outTo = new int[E + h.rootType.size()], outEdge = new int[outTo.length];
        int[] deg = new int[N];
        for (int i = 0; i < E; i++) deg[h.from.a[i]]++;
        deg[ROOT] = h.rootType.size();
        for (int i = 0; i < N; i++) outStart[i + 1] = outStart[i] + deg[i];
        int[] fill = Arrays.copyOf(outStart, N);
        for (int i = 0; i < E; i++) { int p = fill[h.from.a[i]]++; outTo[p] = h.to.a[i]; outEdge[p] = i; }
        for (int r : h.rootType.keySet()) { int p = fill[ROOT]++; outTo[p] = r; outEdge[p] = -1; }
        // 역후위 순서(반복 DFS)
        int[] order = new int[N], rpo = new int[N];
        Arrays.fill(rpo, -1);
        int[] stack = new int[N], it = new int[N];
        boolean[] seen = new boolean[N];
        int sp = 0, cnt = 0;
        stack[sp++] = ROOT; seen[ROOT] = true; it[ROOT] = outStart[ROOT];
        while (sp > 0) {
            int v = stack[sp - 1];
            if (it[v] < outStart[v + 1]) {
                int w = outTo[it[v]++];
                if (!seen[w]) { seen[w] = true; it[w] = outStart[w]; stack[sp++] = w; }
            } else { sp--; order[cnt++] = v; }
        }
        int reach = cnt;
        int[] rpoList = new int[reach];
        for (int i = 0; i < reach; i++) { rpoList[i] = order[reach - 1 - i]; rpo[rpoList[i]] = i; }
        // 선행자 목록
        int[] inDeg = new int[N];
        for (int v = 0; v < N; v++) if (seen[v]) for (int p = outStart[v]; p < outStart[v + 1]; p++) inDeg[outTo[p]]++;
        int[] inStart = new int[N + 1];
        for (int i = 0; i < N; i++) inStart[i + 1] = inStart[i] + inDeg[i];
        int[] inFrom = new int[inStart[N]];
        int[] f2 = Arrays.copyOf(inStart, N);
        for (int v = 0; v < N; v++) if (seen[v]) for (int p = outStart[v]; p < outStart[v + 1]; p++) inFrom[f2[outTo[p]]++] = v;
        // Cooper-Harvey-Kennedy 지배자 계산
        int[] idom = new int[N];
        Arrays.fill(idom, -1);
        idom[ROOT] = ROOT;
        boolean changed = true;
        int rounds = 0;
        while (changed) {
            changed = false; rounds++;
            for (int i = 1; i < reach; i++) {
                int b = rpoList[i], nd = -1;
                for (int p = inStart[b]; p < inStart[b + 1]; p++) {
                    int pr = inFrom[p];
                    if (idom[pr] == -1) continue;
                    if (nd == -1) nd = pr;
                    else { int x = pr, y = nd; while (x != y) { while (rpo[x] > rpo[y]) x = idom[x]; while (rpo[y] > rpo[x]) y = idom[y]; } nd = x; }
                }
                if (idom[b] != nd) { idom[b] = nd; changed = true; }
            }
        }
        long[] retained = new long[N];
        for (int i = reach - 1; i >= 1; i--) { int v = rpoList[i]; retained[v] += h.shallow[v]; retained[idom[v]] += retained[v]; }
        double secs = (System.nanoTime() - s) / 1e9;

        System.out.printf("② HPROF 읽기 — 파일 %.1f MiB · 노드 %,d개(클래스 %,d) · 참조 %,d개 · GC 루트 기록 %,d개(서로 다른 객체 %,d) · 루트에서 닿는 노드 %,d · 지배자 반복 %d회 · %.1f초%n",
                Files.size(f) / 1048576.0, h.n, h.classCount, E, h.rootCount, h.rootType.size(), reach - 1, rounds, secs);
        Map<String, Integer> rootKinds = new TreeMap<>();
        for (String t : h.rootType.values()) rootKinds.merge(t.replaceAll("#\\d+", ""), 1, Integer::sum);
        System.out.println("   루트 종류: " + rootKinds);

        // 히스토그램
        Map<String, long[]> histo = new HashMap<>();
        for (int v = 0; v < h.n; v++) if (seen[v] && h.classOf[v] != -1) { long[] x = histo.computeIfAbsent(h.name(v), k -> new long[2]); x[0]++; x[1] += h.shallow[v]; }
        System.out.println("③ 클래스 히스토그램(shallow 크기 순, 상위 6)");
        histo.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1])).limit(6)
                .forEach(e -> System.out.printf("   %-42s %,9d개 %,14d 바이트%n", e.getKey(), e.getValue()[0], e.getValue()[1]));

        // 지배자 트리 최상위
        System.out.println("④ 지배자 트리 — 가상 루트 바로 아래(retained 순, 상위 6)");
        List<Integer> top = new ArrayList<>();
        for (int i = 1; i < reach; i++) if (idom[rpoList[i]] == ROOT) top.add(rpoList[i]);
        top.sort((x, y) -> Long.compare(retained[y], retained[x]));
        long total = 0;
        for (int i = 1; i < reach; i++) total += h.shallow[rpoList[i]];
        for (int v : top.subList(0, Math.min(6, top.size())))
            System.out.printf("   %-42s shallow %,10d · retained %,12d (%4.1f%%) · 루트: %s%n", h.name(v), h.shallow[v], retained[v], retained[v] * 100.0 / total, h.rootType.getOrDefault(v, "-"));
        System.out.printf("   (닿는 객체 shallow 합 %,d 바이트)%n", total);

        // 가장 큰 것의 지배자 사슬 아래로
        System.out.println("⑤ 가장 큰 항목을 따라 내려가기 (각 단계에서 retained가 가장 큰 자식)");
        Map<Integer, List<Integer>> kids = new HashMap<>();
        for (int i = 1; i < reach; i++) kids.computeIfAbsent(idom[rpoList[i]], k -> new ArrayList<>()).add(rpoList[i]);
        int cur = top.get(0);
        for (int depth = 0; depth < 6 && cur >= 0; depth++) {
            List<Integer> ch = kids.getOrDefault(cur, List.of());
            System.out.printf("   %s%-40s shallow %,10d · retained %,12d · 직접 지배하는 객체 %,d개%n", "  ".repeat(depth), h.name(cur), h.shallow[cur], retained[cur], ch.size());
            cur = ch.stream().max(Comparator.comparingLong(x -> retained[x])).orElse(-1);
        }
        // Session 하나, Config, 공유
        int session = -1, config = -1;
        for (int i = 1; i < reach; i++) {
            int v = rpoList[i];
            if (h.classOf[v] < 0) continue;                  // 클래스 노드 제외
            if (session < 0 && h.name(v).endsWith("LeakApp$Session")) session = v;
            if (config < 0 && h.name(v).endsWith("LeakApp$Config")) config = v;
        }
        System.out.println("⑥ shallow vs retained, 공유 객체, 루트까지의 경로");
        System.out.printf("   Session 하나: shallow %,d · retained %,d  ← payload(2 KiB)·user 문자열은 포함, 공유 Config(1 MiB)는 불포함%n", h.shallow[session], retained[session]);
        System.out.printf("   Config: shallow %,d · retained %,d · 직접 지배자 = %s (여러 세션이 함께 가리키니 그 공통 조상)%n", h.shallow[config], retained[config], h.name(idom[config]));
        long sumSessions = 0; int ns = 0;
        for (int i = 1; i < reach; i++) { int v = rpoList[i]; if (h.classOf[v] >= 0 && h.name(v).endsWith("LeakApp$Session")) { sumSessions += retained[v]; ns++; } }
        int map = idom[idom[config]];
        System.out.printf("   Session %,d개의 retained 합 %,d 바이트 · 캐시(%s) retained %,d 바이트 · 차이 %,d = 공유 Config + HashMap$Node·Long 키·표 배열%n", ns, sumSessions, h.name(map), retained[map], retained[map] - sumSessions);
        // 루트까지의 경로: BFS(가장 짧은 길)
        int target = -1;
        for (int p = outStart[session]; p < outStart[session + 1]; p++) if (h.edgeName.get(outEdge[p]).equals("payload")) target = outTo[p];
        printPath(h, target, outStart, outTo, outEdge, ROOT, N, "Session.payload의 byte[]");
        int scratch = -1;
        for (int v : top) if (h.name(v).equals("byte[]") && h.shallow[v] > (7 << 20)) scratch = v;
        if (scratch >= 0) printPath(h, scratch, outStart, outTo, outEdge, ROOT, N, "8 MiB byte[]");
    }

    static void printPath(Heap h, int target, int[] outStart, int[] outTo, int[] outEdge, int ROOT, int N, String label) {
        int[] parent = new int[N], via = new int[N];
        Arrays.fill(parent, -2);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        parent[ROOT] = -1; q.add(ROOT);
        while (!q.isEmpty() && parent[target] == -2) {
            int v = q.poll();
            for (int p = outStart[v]; p < outStart[v + 1]; p++) { int w = outTo[p]; if (parent[w] == -2) { parent[w] = v; via[w] = outEdge[p]; q.add(w); } }
        }
        List<String> chain = new ArrayList<>();
        for (int v = target; v != ROOT; v = parent[v]) {
            String fld = via[v] >= 0 ? h.edgeName.get(via[v]) : null;
            chain.add(h.name(v) + (h.rootType.containsKey(v) && parent[v] == ROOT ? "  ← GC 루트: " + h.rootType.get(v) : "") + (fld != null ? "   ↑ ." + fld : ""));
        }
        System.out.println("   " + label + "에서 GC 루트까지 (가장 짧은 길):");
        for (String c : chain) System.out.println("      " + c);
    }
}
