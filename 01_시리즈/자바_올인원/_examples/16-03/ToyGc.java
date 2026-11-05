import java.nio.file.*;
import java.util.*;

/**
 * 16-03 GC 기본 알고리즘 — 장난감 힙(칸 배열)에서 참조 카운팅·마크-스윕·마크-컴팩트·복사를 직접 돌려 보고,
 * 단편화와 일의 양을 비교. 이어서 파이썬의 참조 카운팅·순환, HotSpot Serial GC의 복사(젊은) vs 압축(전체).
 *   javac -d out ToyGc.java && java -Dstdout.encoding=UTF-8 -cp out ToyGc
 */
public class ToyGc {
    // ── 장난감 힙: 객체 = [크기, 참조1, 참조2, 데이터…] 를 칸 배열에 연속으로 둠. 참조는 객체 시작 칸 번호(-1 = 없음)
    static final int HEAP = 4096;
    static long seed = 0x9E3779B97F4A7C15L;
    static int rnd(int n) { seed ^= seed << 13; seed ^= seed >>> 7; seed ^= seed << 17; return (int) Long.remainderUnsigned(seed, n); }

    static int[] heap;
    static List<Integer> objs;      // 할당된 객체 시작 칸
    static int[] roots;

    static void build() {
        seed = 0x9E3779B97F4A7C15L;
        heap = new int[HEAP]; objs = new ArrayList<>();
        int top = 0;
        while (true) {
            int size = 3 + rnd(4);                       // 3~6칸 (헤더 3 + 데이터 0~3)
            if (top + size > HEAP) break;
            heap[top] = size; heap[top + 1] = -1; heap[top + 2] = -1;
            if (!objs.isEmpty() && rnd(10) < 7) heap[top + 1] = objs.get(rnd(objs.size()));
            if (!objs.isEmpty() && rnd(10) < 3) heap[top + 2] = objs.get(rnd(objs.size()));
            objs.add(top); top += size;
        }
        for (int i = 0; i < 40; i++) { int x = objs.get(rnd(objs.size())), y = objs.get(rnd(objs.size())); heap[x + 2] = y; heap[y + 2] = x; }   // 서로 가리키는 쌍(순환) 40개
        roots = new int[40];
        for (int i = 0; i < roots.length; i++) roots[i] = objs.get(rnd(objs.size()));
    }

    static long work;               // 칸을 읽거나 쓴 횟수
    static int lastLargest;
    static BitSet mark() {
        BitSet marked = new BitSet(HEAP); Deque<Integer> st = new ArrayDeque<>();
        for (int r : roots) st.push(r);
        while (!st.isEmpty()) {
            int o = st.pop(); work++;
            if (o < 0 || marked.get(o)) continue;
            marked.set(o); work += 2;
            st.push(heap[o + 1]); st.push(heap[o + 2]);
        }
        return marked;
    }
    static int liveCells(BitSet m) { int s = 0; for (int o = m.nextSetBit(0); o >= 0; o = m.nextSetBit(o + 1)) s += heap[o]; return s; }

    public static void main(String[] a) throws Exception {
        if (a.length > 1) { child2(a[0], Integer.parseInt(a[1])); return; }
        if (a.length > 0) { child(a[0]); return; }
        build();
        System.out.printf("장난감 힙 %,d칸 · 객체 %,d개 · 루트 %d개%n", HEAP, objs.size(), roots.length);

        // ① 마크-스윕
        work = 0; BitSet m = mark(); long markWork = work;
        int live = liveCells(m), objLive = m.cardinality();
        List<int[]> free = new ArrayList<>(); int run = -1, len = 0;            // 스윕: 처음부터 끝까지 훑어 빈 구간 목록 만들기
        for (int o : objs) { work++; if (!m.get(o)) { if (run < 0) run = o; len += heap[o]; } else if (run >= 0) { free.add(new int[] { run, len }); run = -1; len = 0; } }
        if (run >= 0) free.add(new int[] { run, len });
        int freeCells = free.stream().mapToInt(f -> f[1]).sum(), largest = free.stream().mapToInt(f -> f[1]).max().orElse(0);
        System.out.println("① 마크-스윕");
        System.out.printf("   살아 있는 객체 %d개(%d칸) · 표시 작업 %,d · 스윕 작업 %,d(객체 전부를 훑음)%n", objLive, live, markWork, work - markWork);
        System.out.printf("   빈 칸 %,d칸이 %d조각으로 흩어짐 · 가장 큰 조각 %d칸 → %d칸짜리 객체는? 빈 칸 합계로는 충분하지만 못 들어감(단편화)%n", freeCells, free.size(), largest, largest + 1);
        System.out.printf("   (조각 크기: 6칸 이하 %d개 · 7~30칸 %d개 · 31칸 이상 %d개)%n", free.stream().filter(f -> f[1] <= 6).count(), free.stream().filter(f -> f[1] > 6 && f[1] <= 30).count(), free.stream().filter(f -> f[1] > 30).count());
        lastLargest = largest;

        // ② 마크-컴팩트 (LISP2: 새 주소 계산 → 참조 고치기 → 밀어 붙이기)
        work = 0; m = mark(); markWork = work;
        Map<Integer, Integer> fwd = new HashMap<>(); int dest = 0;
        for (int o : objs) { work++; if (m.get(o)) { fwd.put(o, dest); dest += heap[o]; } }                  // 1번째 훑기
        for (int r = 0; r < roots.length; r++) roots[r] = fwd.get(roots[r]);
        for (int o : objs) { work++; if (m.get(o)) for (int k = 1; k <= 2; k++) if (heap[o + k] >= 0) heap[o + k] = fwd.get(heap[o + k]); }   // 2번째
        int[] nh = new int[HEAP]; long moved = 0;
        for (int o : objs) { work++; if (m.get(o)) { System.arraycopy(heap, o, nh, fwd.get(o), heap[o]); moved += heap[o]; } }                 // 3번째
        System.out.println("② 마크-컴팩트");
        System.out.printf("   힙을 세 번 훑음(작업 %,d) · 옮긴 칸 %,d · 빈 칸 %,d칸이 한 덩어리(%d번 칸부터) → %d칸 객체도 들어감%n", work - markWork, moved, HEAP - dest, dest, lastLargest + 1);

        // ③ 복사 (체니): 절반 공간으로 살아 있는 것만 복사
        build(); work = 0;
        int[] to = new int[HEAP]; Map<Integer, Integer> fw = new HashMap<>(); int free2 = 0, scan = 0;
        for (int r = 0; r < roots.length; r++) { int o = roots[r]; if (!fw.containsKey(o)) { System.arraycopy(heap, o, to, free2, heap[o]); work += heap[o]; fw.put(o, free2); free2 += heap[o]; } roots[r] = fw.get(o); }
        while (scan < free2) {
            for (int k = 1; k <= 2; k++) { int o = to[scan + k]; if (o < 0) continue; if (!fw.containsKey(o)) { System.arraycopy(heap, o, to, free2, heap[o]); work += heap[o]; fw.put(o, free2); free2 += heap[o]; } to[scan + k] = fw.get(o); }
            work++; scan += to[scan];
        }
        System.out.println("③ 복사(체니)");
        System.out.printf("   살아 있는 것만 훑고 복사(작업 %,d) — 죽은 객체 %,d개는 아예 안 봄 · 새 공간 빈 칸 한 덩어리 · 대가: 힙의 절반을 비워 둬야 함%n", work, objs.size() - fw.size());

        // ④ 참조 카운팅
        build();
        int[] rc = new int[HEAP];
        for (int o : objs) for (int k = 1; k <= 2; k++) if (heap[o + k] >= 0) rc[heap[o + k]]++;
        for (int r : roots) rc[r]++;
        BitSet alive = mark();
        int rcZero = 0, rcLeak = 0;
        for (int o : objs) { if (rc[o] == 0) rcZero++; else if (!alive.get(o)) rcLeak++; }
        System.out.println("④ 참조 카운팅");
        System.out.printf("   카운트 0이라 바로 해제 %d개 · 닿지 않는데 카운트가 남은(쓰레기를 가리키는 쓰레기·순환) %d개 → 한 번에 못 치움%n", rcZero, rcLeak);
        System.out.println("   (0이 된 객체를 풀면 그 객체가 가리키던 것의 카운트가 줄어 연쇄 해제 — 순환만 끝까지 남음)");
        int changed = 1, freedTotal = rcZero; BitSet freed = new BitSet(HEAP);
        for (int o : objs) if (rc[o] == 0) freed.set(o);
        Deque<Integer> q = new ArrayDeque<>(); for (int o = freed.nextSetBit(0); o >= 0; o = freed.nextSetBit(o + 1)) q.add(o);
        while (!q.isEmpty()) { int o = q.poll(); for (int k = 1; k <= 2; k++) { int t = heap[o + k]; if (t >= 0 && --rc[t] == 0 && !freed.get(t)) { freed.set(t); q.add(t); freedTotal++; } } }
        int cyc = 0; for (int o : objs) if (!alive.get(o) && !freed.get(o)) cyc++;
        System.out.printf("   연쇄 해제까지 하면 %d개 해제 · 순환에 갇혀 끝까지 못 치운 쓰레기 %d개%n", freedTotal, cyc);

        python();
        hotspot();
        scale();
    }

    // ───────────── ⑦ 실제 GC의 일은 '살아 있는 양'에 비례 ─────────────
    static List<Double> pauses(String kind, String... args) throws Exception {
        Path log = Files.createTempFile("gc", ".log");
        List<String> cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-XX:+UseSerialGC", "-Xms768m", "-Xmx768m", "-Xmn384m",
                "-Xlog:gc:file=" + log, "-cp", System.getProperty("java.class.path"), "ToyGc"));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start(); p.getInputStream().readAllBytes(); p.waitFor();
        List<Double> r = new ArrayList<>();
        for (String l : Files.readAllLines(log)) { var mm = java.util.regex.Pattern.compile("Pause " + kind + ".* ([0-9.]+)ms").matcher(l); if (mm.find()) r.add(Double.parseDouble(mm.group(1))); }
        return r;
    }
    static void scale() throws Exception {
        System.out.println("⑦ 살아 있는 양을 바꿔 가며 (새 JVM, Serial, 힙 768 MiB 고정 · 젊은 세대 384 MiB)");
        for (int mib : new int[] { 0, 20, 80 }) {
            List<Double> y = pauses("Young", "copy", "" + mib);
            System.out.printf("   젊은 GC(복사) — 젊은 세대에 살아 있는 %3d MiB → 첫 젊은 GC %6.2f ms%n", mib, y.isEmpty() ? -1 : y.get(0));
        }
        for (int mib : new int[] { 0, 40, 160 }) {
            List<Double> f = pauses("Full", "full", "" + mib); Collections.sort(f);
            System.out.printf("   전체 GC(마크-컴팩트) — 살아 있는 %3d MiB → 가운데 %6.2f ms%n", mib, f.isEmpty() ? -1 : f.get(f.size() / 2));
        }
    }

    // ───────────── ⑤ 파이썬의 참조 카운팅 ─────────────
    static void python() throws Exception {
        System.out.println("⑤ 파이썬(CPython) — 참조 카운팅 + 순환 수거기");
        String py = String.join("\n",
                "import sys, gc",
                "class N: pass",
                "a = N(); print('a를 가리키는 수(getrefcount는 인자로 +1):', sys.getrefcount(a))",
                "b = a; print('b = a 뒤:', sys.getrefcount(a))",
                "del b; print('del b 뒤:', sys.getrefcount(a))",
                "gc.disable()",
                "for i in range(1000):",
                "    x = N(); y = N(); x.other = y; y.other = x",
                "del x, y",
                "print('순환 1000쌍을 버린 뒤, 수거기 없이 남은 N 객체:', sum(1 for o in gc.get_objects() if type(o) is N) - 1)",
                "print('gc.collect()가 찾은 쓰레기:', gc.collect())",
                "print('수거 뒤 남은 N 객체:', sum(1 for o in gc.get_objects() if type(o) is N) - 1)");
        Path script = Files.createTempFile("rc", ".py"); Files.writeString(script, py);            // 한글이 든 소스는 명령행 인자 대신 UTF-8 파일로 넘김
        ProcessBuilder pb = new ProcessBuilder("python3", script.toString()).redirectErrorStream(true); pb.environment().put("PYTHONIOENCODING", "utf-8");
        Process p = pb.start();
        new String(p.getInputStream().readAllBytes(), "UTF-8").lines().forEach(l -> System.out.println("   " + l));
        if (p.waitFor() != 0) System.out.println("   (python3 없음)");
    }

    // ───────────── ⑥ HotSpot Serial GC: 젊은 GC(복사) vs 전체 GC(마크-컴팩트) ─────────────
    static void hotspot() throws Exception {
        System.out.println("⑥ HotSpot Serial GC — 살아 있는 데이터 약 40 MiB를 쥔 채 (새 JVM, -XX:+UseSerialGC -Xmx256m)");
        Path log = Files.createTempFile("gc", ".log");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-XX:+UseSerialGC", "-Xmx256m", "-Xlog:gc:file=" + log,
                "-cp", System.getProperty("java.class.path"), "ToyGc", "serial").redirectErrorStream(true).start();
        p.getInputStream().readAllBytes(); p.waitFor();
        List<Double> young = new ArrayList<>(), full = new ArrayList<>();
        for (String l : Files.readAllLines(log)) {
            var mm = java.util.regex.Pattern.compile("Pause (Young|Full).* ([0-9.]+)ms").matcher(l);
            if (mm.find()) (mm.group(1).equals("Young") ? young : full).add(Double.parseDouble(mm.group(2)));
        }
        double first = young.isEmpty() ? 0 : young.get(0);
        Collections.sort(young); Collections.sort(full);
        System.out.printf("   젊은 GC(복사) %d번 · 첫 번째(40 MiB를 만드는 중 — 그것을 복사) %.2f ms · 가운데 %.2f ms%n", young.size(), first, young.isEmpty() ? 0 : young.get(young.size() / 2));
        System.out.printf("   전체 GC(마크-컴팩트, System.gc) %d번 · 가운데 %.2f ms%n", full.size(), full.isEmpty() ? 0 : full.get(full.size() / 2));
        System.out.println("   → 젊은 GC는 젊은 세대에서 살아 있는 것만 복사 — 40 MiB를 옮길 때만 비싸고, 늙은 세대로 간 뒤엔 거의 공짜");
    }
    static Object keepAlive;
    static void child2(String mode, int mib) {
        List<int[]> live = new ArrayList<>(); for (int i = 0; i < mib * 1024; i++) live.add(new int[252]);   // 1 KiB짜리 객체 × mib·1024개
        keepAlive = live; long s = 0;
        if (mode.equals("copy")) { for (int r = 0; r < 20_000_000; r++) { int[] g = new int[14]; g[r & 7] = r; s += g[r & 7]; } }      // 에덴이 차서 젊은 GC 발생
        else { System.gc(); for (int i = 0; i < 7; i++) System.gc(); }
        if (s == 42) System.out.println();
    }
    static void child(String mode) {
        List<int[]> live = new ArrayList<>(); for (int i = 0; i < 40_000; i++) live.add(new int[256]);    // 약 40 MiB를 살려 둠
        keepAlive = live; long s = 0;
        for (int r = 0; r < 3_000_000; r++) { int[] g = new int[64]; g[r & 63] = r; s += g[r & 63]; }      // 짧게 사는 쓰레기 → 젊은 GC
        for (int i = 0; i < 5; i++) System.gc();                                                          // 전체 GC
        if (s == 42) System.out.println();
    }
}
