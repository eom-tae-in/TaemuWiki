import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.SplittableRandom;
import java.util.Stack;
import java.util.StringTokenizer;
import java.util.stream.Stream;

/**
 * 28-07 코딩 테스트용 자바 치트시트 실습. 코딩 테스트에서 자주 시간을 잡아먹는 것들을 재요.
 * 실행: java -Dstdout.encoding=UTF-8 CheatLab.java   (약 30초, work/는 끝나면 지워요)
 */
public class CheatLab {
    static final Path WORK = Path.of("work");
    static final Path CLASSES = WORK.resolve("classes");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final int N = 1_000_000;

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args); return; }
        deleteWork();
        Files.createDirectories(CLASSES);
        StringWriter err = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow()
                .run(new PrintWriter(err), new PrintWriter(err), "-d", CLASSES.toString(), "CheatLab.java");
        if (rc != 0) throw new IllegalStateException(err.toString());
        try {
            input();
            output();
            sorting();
            structures();
            recursion();
            pitfalls();
            templates();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① 입력: 정수 100만 개 읽기 ─────────────
    static void input() throws Exception {
        Path in = WORK.resolve("in.txt");
        SplittableRandom r = new SplittableRandom(28_07);           // 입력 파일 내용만 정해요(출력값을 맞히지 않아요)
        StringBuilder sb = new StringBuilder().append(N).append('\n');
        for (int i = 0; i < N; i++) sb.append(r.nextInt(-1_000_000_000, 1_000_000_000)).append(i % 10 == 9 ? '\n' : ' ');
        Files.writeString(in, sb);
        System.out.printf("① 입력: 정수 %,d개(%,d KB)를 읽어 합치기 — 자식 JVM, 각 3번 중 최소%n", N, Files.size(in) >> 10);
        for (String how : List.of("scanner", "tokenizer", "split", "datain", "bytes")) {
            long best = Long.MAX_VALUE;
            String sum = "";
            for (int k = 0; k < 3; k++) {
                List<String> out = runChild(List.of(), "in", how, in.toString());
                String[] f = out.get(out.size() - 1).split(" ");
                best = Math.min(best, Long.parseLong(f[0]));
                sum = f[1];
            }
            System.out.printf("  %-34s %,5d ms (합 %s)%n", label(how), best, sum);
        }
    }

    static String label(String how) {
        return switch (how) {
            case "scanner" -> "Scanner.nextInt()";
            case "tokenizer" -> "BufferedReader + StringTokenizer";
            case "split" -> "BufferedReader + String.split(\" \")";
            case "datain" -> "BufferedInputStream.read() 한 바이트씩";
            case "bytes" -> "byte[] 버퍼를 직접 들고 파싱";
            case "println" -> "System.out.println 한 줄씩";
            case "sb" -> "StringBuilder에 모아 한 번에 print";
            case "bw" -> "BufferedWriter(64KB)";
            case "pw" -> "PrintWriter(BufferedWriter), 끝에 flush";
            default -> how;
        };
    }

    // ───────────── ② 출력: 20만 줄 쓰기 ─────────────
    static void output() throws Exception {
        System.out.println("② 출력: 숫자 200,000줄 쓰기 — 자식 JVM 표준 출력은 파일로, 각 3번 중 최소");
        for (String how : List.of("println", "sb", "bw", "pw")) {
            long best = Long.MAX_VALUE;
            long size = 0;
            for (int k = 0; k < 3; k++) {
                Path out = WORK.resolve("out-" + how + ".txt");
                List<String> err = runChildTo(out, "out", how);
                best = Math.min(best, Long.parseLong(err.get(err.size() - 1)));
                size = Files.size(out);
            }
            System.out.printf("  %-34s %,5d ms (%,d 바이트)%n", label(how), best, size);
        }
    }

    // ───────────── ③ 정렬 ─────────────
    static void sorting() {
        System.out.println("③ 정렬: 무작위 정수 100만 개 — 각 5번 중 최소");
        SplittableRandom r = new SplittableRandom(7);
        int[] base = r.ints(N).toArray();
        long prim = best(() -> { int[] a = base.clone(); Arrays.sort(a); return a[0]; });
        long boxed = best(() -> { Integer[] a = Arrays.stream(base).boxed().toArray(Integer[]::new); Arrays.sort(a); return a[0]; });
        long list = best(() -> { List<Integer> a = new ArrayList<>(N); for (int v : base) a.add(v); a.sort(null); return a.get(0); });
        long par = best(() -> { int[] a = base.clone(); Arrays.parallelSort(a); return a[0]; });
        System.out.printf("  int[] Arrays.sort %d ms · Integer[] Arrays.sort %d ms · ArrayList.sort %d ms · int[] parallelSort %d ms (CPU %d개)%n",
                prim, boxed, list, par, Runtime.getRuntime().availableProcessors());
        int[][] pts = {{3, 1}, {1, 2}, {3, 0}, {1, 1}};
        int[][] p2 = pts.clone();
        Arrays.sort(p2, Comparator.<int[]>comparingInt(p -> p[0]).thenComparingInt(p -> -p[1]));
        System.out.printf("  2차원 정렬(x 오름, y 내림): %s%n", Arrays.deepToString(p2));
    }

    // ───────────── ④ 자료구조 ─────────────
    static void structures() {
        System.out.println("④ 스택·큐·우선순위 큐: push/pop(또는 offer/poll) 100만 번씩 — 각 5번 중 최소");
        best(() -> { Deque<Integer> d = new ArrayDeque<>(); for (int i = 0; i < N; i++) d.push(i); int s = 0; while (!d.isEmpty()) s += d.pop(); return s; });   // 데우기
        long stack = best(() -> { Stack<Integer> d = new Stack<>(); for (int i = 0; i < N; i++) d.push(i); int s = 0; while (!d.isEmpty()) s += d.pop(); return s; });
        long linked = best(() -> { LinkedList<Integer> d = new LinkedList<>(); for (int i = 0; i < N; i++) d.push(i); int s = 0; while (!d.isEmpty()) s += d.pop(); return s; });
        long deque = best(() -> { Deque<Integer> d = new ArrayDeque<>(); for (int i = 0; i < N; i++) d.push(i); int s = 0; while (!d.isEmpty()) s += d.pop(); return s; });
        long intArr = best(() -> { int[] st = new int[N]; int top = 0; for (int i = 0; i < N; i++) st[top++] = i; int s = 0; while (top > 0) s += st[--top]; return s; });
        System.out.printf("  ArrayDeque %d ms · Stack %d ms · LinkedList %d ms · int[] + top 변수 %d ms%n", deque, stack, linked, intArr);
        SplittableRandom r = new SplittableRandom(11);
        int[] vals = r.ints(N).toArray();
        long pq = best(() -> { PriorityQueue<Integer> q = new PriorityQueue<>(); for (int v : vals) q.offer(v); int s = 0; while (!q.isEmpty()) s ^= q.poll(); return s; });
        long pqRev = best(() -> { PriorityQueue<Integer> q = new PriorityQueue<>(Comparator.reverseOrder()); for (int v : vals) q.offer(v); int s = 0; while (!q.isEmpty()) s ^= q.poll(); return s; });
        System.out.printf("  PriorityQueue(최소 힙) %d ms · PriorityQueue(reverseOrder, 최대 힙) %d ms%n", pq, pqRev);
    }

    // ───────────── ⑤ 재귀 깊이 ─────────────
    static int depth;

    static void dive() { depth++; dive(); }

    static void recursion() throws Exception {
        System.out.println("⑤ 재귀 깊이: StackOverflowError가 날 때까지(인자 없는 재귀)");
        depth = 0;
        try { dive(); } catch (StackOverflowError e) { /* 깊이만 봐요 */ }
        int mainDepth = depth;
        int[] big = new int[1];
        Thread t = new Thread(null, () -> { depth = 0; try { dive(); } catch (StackOverflowError e) { big[0] = depth; } }, "big", 256L << 20);
        t.start();
        t.join();
        List<String> xss = runChild(List.of("-Xss16m"), "depth");
        System.out.printf("  main 스레드(기본 스택) %,d단계 · new Thread(…, 256 MB 스택) %,d단계 · -Xss16m의 main %s단계%n", mainDepth, big[0], xss.get(xss.size() - 1));
    }

    // ───────────── ⑥ 함정 ─────────────
    static void pitfalls() {
        System.out.println("⑥ 자주 틀리는 것");
        Integer[] a = {Integer.MIN_VALUE, 5, Integer.MAX_VALUE, -3};
        Integer[] b = a.clone();
        Arrays.sort(a, (x, y) -> x - y);
        Arrays.sort(b, Integer::compare);
        System.out.printf("  비교자 (x, y) -> x - y : %s ← 넘침으로 틀림 · Integer::compare : %s%n", Arrays.toString(a), Arrays.toString(b));
        int big = 1_000_000;
        System.out.printf("  int 곱 넘침: 1_000_000 * 1_000_000 = %d · (long) 먼저: %d · Math.multiplyExact → %s%n", big * big, (long) big * big, tryExact(big));
        System.out.printf("  나머지: -7 %% 3 = %d · Math.floorMod(-7, 3) = %d · (-7 %% 3 + 3) %% 3 = %d%n", -7 % 3, Math.floorMod(-7, 3), (-7 % 3 + 3) % 3);
        int[] sorted = {1, 3, 5, 7};
        System.out.printf("  Arrays.binarySearch([1,3,5,7], 4) = %d → 넣을 자리 %d · 5를 찾으면 %d%n",
                Arrays.binarySearch(sorted, 4), -Arrays.binarySearch(sorted, 4) - 1, Arrays.binarySearch(sorted, 5));
        Integer x = 1000, y = 1000;
        List<Integer> l = new ArrayList<>(List.of(10, 20, 30));
        l.remove(Integer.valueOf(10));
        l.remove(0);
        System.out.printf("  Integer 1000 == 1000 → %b · list.remove(Integer.valueOf(10)) 뒤 remove(0) → %s (값 지우기 vs 인덱스 지우기)%n", x == y, l);
        char c = 'a';
        c += 2;
        System.out.printf("  char 연산: 'a' + 2 = %d · c += 2 → %c · (char) ('a' + 25) = %c · 'z' - 'a' = %d%n", 'a' + 2, c, (char) ('a' + 25), 'z' - 'a');
    }

    // ───────────── ⑦ 템플릿이 맞게 도는지 ─────────────
    static void templates() {
        System.out.println("⑦ 템플릿 확인(작은 입력)");
        // BFS: 격자 최단 거리 (#는 벽)
        String[] grid = {"S.#.", "..#.", "...G"};
        System.out.println("  BFS 격자 S→G 최단 거리: " + bfs(grid));
        // 다익스트라
        int n = 5;
        List<List<int[]>> g = new ArrayList<>();
        for (int i = 0; i < n; i++) g.add(new ArrayList<>());
        int[][] edges = {{0, 1, 4}, {0, 2, 1}, {2, 1, 2}, {1, 3, 1}, {2, 3, 5}, {3, 4, 3}};
        for (int[] e : edges) { g.get(e[0]).add(new int[]{e[1], e[2]}); g.get(e[1]).add(new int[]{e[0], e[2]}); }
        System.out.println("  다익스트라 0에서 각 정점까지: " + Arrays.toString(dijkstra(g, 0)));
        // 유니온 파인드
        int[] parent = new int[6];
        for (int i = 0; i < 6; i++) parent[i] = i;
        union(parent, 0, 1); union(parent, 2, 3); union(parent, 1, 3);
        System.out.println("  유니온 파인드 (0-1, 2-3, 1-3): find(0)==find(2) " + (find(parent, 0) == find(parent, 2)) + " · find(4)==find(5) " + (find(parent, 4) == find(parent, 5)));
        // 이분 탐색 lower bound
        int[] arr = {1, 2, 2, 2, 5, 7};
        System.out.println("  lowerBound(2) " + lowerBound(arr, 2) + " · upperBound(2) " + lowerBound(arr, 3) + " · 2의 개수 " + (lowerBound(arr, 3) - lowerBound(arr, 2)) + " · lowerBound(6) " + lowerBound(arr, 6));
        // 수학
        System.out.println("  gcd(84, 36) " + gcd(84, 36) + " · lcm(4, 6) " + 4 / gcd(4, 6) * 6 + " · 2^30 mod 1e9+7 " + modPow(2, 30, 1_000_000_007) + " · 2^100 mod 1e9+7 " + modPow(2, 100, 1_000_000_007)
                + " (BigInteger로 확인 " + java.math.BigInteger.TWO.modPow(java.math.BigInteger.valueOf(100), java.math.BigInteger.valueOf(1_000_000_007)) + ")");
        // 누적 합
        int[] v = {3, 1, 4, 1, 5, 9, 2, 6};
        long[] pre = new long[v.length + 1];
        for (int i = 0; i < v.length; i++) pre[i + 1] = pre[i] + v[i];
        System.out.println("  누적 합: 구간 [2, 5] 합 " + (pre[6] - pre[2]) + " · 전체 " + pre[v.length]);
    }

    static int bfs(String[] grid) {
        int h = grid.length, w = grid[0].length();
        int[][] dist = new int[h][w];
        for (int[] row : dist) Arrays.fill(row, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        int[] dy = {-1, 1, 0, 0}, dx = {0, 0, -1, 1};
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (grid[y].charAt(x) == 'S') { dist[y][x] = 0; q.add(new int[]{y, x}); }
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (grid[c[0]].charAt(c[1]) == 'G') return dist[c[0]][c[1]];
            for (int d = 0; d < 4; d++) {
                int ny = c[0] + dy[d], nx = c[1] + dx[d];
                if (ny < 0 || nx < 0 || ny >= h || nx >= w || dist[ny][nx] >= 0 || grid[ny].charAt(nx) == '#') continue;
                dist[ny][nx] = dist[c[0]][c[1]] + 1;
                q.add(new int[]{ny, nx});
            }
        }
        return -1;
    }

    static long[] dijkstra(List<List<int[]>> g, int src) {
        long[] dist = new long[g.size()];
        Arrays.fill(dist, Long.MAX_VALUE);
        dist[src] = 0;
        PriorityQueue<long[]> pq = new PriorityQueue<>(Comparator.comparingLong(a -> a[1]));
        pq.add(new long[]{src, 0});
        while (!pq.isEmpty()) {
            long[] cur = pq.poll();
            int u = (int) cur[0];
            if (cur[1] > dist[u]) continue;                 // 오래된 항목은 건너뛰기
            for (int[] e : g.get(u)) {
                long nd = dist[u] + e[1];
                if (nd < dist[e[0]]) { dist[e[0]] = nd; pq.add(new long[]{e[0], nd}); }
            }
        }
        return dist;
    }

    static int find(int[] p, int x) { while (p[x] != x) { p[x] = p[p[x]]; x = p[x]; } return x; }   // 경로 절반 압축

    static void union(int[] p, int a, int b) { p[find(p, a)] = find(p, b); }

    static int lowerBound(int[] a, int key) {                 // key 이상인 첫 위치
        int lo = 0, hi = a.length;
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (a[mid] < key) lo = mid + 1; else hi = mid; }
        return lo;
    }

    static long gcd(long a, long b) { return b == 0 ? a : gcd(b, a % b); }

    static long modPow(long base, long exp, long mod) {
        long r = 1;
        base %= mod;
        while (exp > 0) { if ((exp & 1) == 1) r = r * base % mod; base = base * base % mod; exp >>= 1; }
        return r;
    }

    static String tryExact(int v) {
        try { return String.valueOf(Math.multiplyExact(v, v)); } catch (ArithmeticException e) { return "ArithmeticException(" + e.getMessage() + ")"; }
    }

    // ───────────── 자식 JVM ─────────────
    static void child(String[] args) throws Exception {
        switch (args[0]) {
            case "in" -> {
                long t = System.nanoTime();
                long sum = 0;
                switch (args[1]) {
                    case "scanner" -> {
                        Scanner sc = new Scanner(new FileInputStream(args[2]));
                        int n = sc.nextInt();
                        for (int i = 0; i < n; i++) sum += sc.nextInt();
                    }
                    case "tokenizer" -> {
                        BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(args[2])));
                        int n = Integer.parseInt(br.readLine().trim());
                        StringTokenizer st = new StringTokenizer("");
                        for (int i = 0; i < n; i++) {
                            while (!st.hasMoreTokens()) st = new StringTokenizer(br.readLine());
                            sum += Integer.parseInt(st.nextToken());
                        }
                    }
                    case "split" -> {
                        BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(args[2])));
                        int n = Integer.parseInt(br.readLine().trim());
                        int read = 0;
                        while (read < n) for (String s : br.readLine().split(" ")) { sum += Integer.parseInt(s); read++; }
                    }
                    case "bytes" -> {
                        FastIn in = new FastIn(new FileInputStream(args[2]));
                        int n = in.nextInt();
                        for (int i = 0; i < n; i++) sum += in.nextInt();
                    }
                    case "datain" -> {
                        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new FileInputStream(args[2]), 1 << 16));
                        int n = nextInt(in);
                        for (int i = 0; i < n; i++) sum += nextInt(in);
                    }
                    default -> throw new IllegalArgumentException(args[1]);
                }
                System.out.println((System.nanoTime() - t) / 1_000_000 + " " + sum);
            }
            case "out" -> {
                long t = System.nanoTime();
                int lines = 200_000;
                switch (args[1]) {
                    case "println" -> { for (int i = 0; i < lines; i++) System.out.println(i); }
                    case "sb" -> { StringBuilder sb = new StringBuilder(); for (int i = 0; i < lines; i++) sb.append(i).append('\n'); System.out.print(sb); System.out.flush(); }
                    case "bw" -> {
                        BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), 1 << 16);
                        for (int i = 0; i < lines; i++) { bw.write(Integer.toString(i)); bw.newLine(); }
                        bw.flush();
                    }
                    case "pw" -> {
                        PrintWriter pw = new PrintWriter(new BufferedWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8)));
                        for (int i = 0; i < lines; i++) pw.println(i);
                        pw.flush();
                    }
                    default -> throw new IllegalArgumentException(args[1]);
                }
                System.err.println((System.nanoTime() - t) / 1_000_000);
            }
            case "depth" -> {
                depth = 0;
                try { dive(); } catch (StackOverflowError e) { /* 깊이만 */ }
                System.out.println(String.format("%,d", depth));
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    /** 코딩 테스트용 빠른 입력: 버퍼를 직접 들고 바이트를 숫자로 바꿔요 */
    static final class FastIn {
        private final java.io.InputStream in;
        private final byte[] buf = new byte[1 << 16];
        private int len, ptr;
        FastIn(java.io.InputStream in) { this.in = in; }
        private int read() throws IOException {
            if (ptr == len) { len = in.read(buf, 0, buf.length); ptr = 0; if (len <= 0) return -1; }
            return buf[ptr++];
        }
        int nextInt() throws IOException {
            int ret = 0, b = read();
            while (b <= ' ') b = read();
            boolean neg = b == '-';
            if (neg) b = read();
            while (b >= '0' && b <= '9') { ret = ret * 10 + (b - '0'); b = read(); }
            return neg ? -ret : ret;
        }
    }

    static int nextInt(DataInputStream in) throws IOException {
        int ret = 0, b = in.read();
        while (b <= ' ') b = in.read();
        boolean neg = b == '-';
        if (neg) b = in.read();
        while (b >= '0' && b <= '9') { ret = ret * 10 + (b - '0'); b = in.read(); }
        return neg ? -ret : ret;
    }

    // ───────────── 도구 ─────────────
    static List<String> runChild(List<String> jvm, String... args) throws Exception {
        ProcessBuilder b = new ProcessBuilder(cmd(jvm, args)).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = b.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        return out;
    }

    static List<String> runChildTo(Path stdout, String... args) throws Exception {
        ProcessBuilder b = new ProcessBuilder(cmd(List.of(), args)).redirectOutput(stdout.toFile());
        b.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = b.start();
        List<String> err = new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        return err;
    }

    static List<String> cmd(List<String> jvm, String... args) {
        List<String> c = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
        c.addAll(jvm);
        c.addAll(List.of("-cp", CLASSES.toString(), "CheatLab"));
        c.addAll(List.of(args));
        return c;
    }

    interface Work { int run(); }

    static long best(Work w) {
        long best = Long.MAX_VALUE;
        int sink = 0;
        for (int i = 0; i < 5; i++) {
            long t = System.nanoTime();
            sink += w.run();
            best = Math.min(best, (System.nanoTime() - t) / 1_000_000);
        }
        if (sink == 42) System.out.print("");
        return best;
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
