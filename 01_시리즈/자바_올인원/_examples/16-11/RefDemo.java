import java.lang.ref.*;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 16-11 참조의 4가지 강도 — 강·소프트·약·팬텀이 GC 앞에서 다르게 행동하는 것, 소프트 참조의 시간·여유 메모리 정책,
 * OOM 직전에 비워지는 소프트 참조, ReferenceQueue, 참조 처리 비용, 소프트 참조 캐시의 함정.
 *   javac -d out RefDemo.java && java -Dstdout.encoding=UTF-8 -cp out RefDemo
 */
public class RefDemo {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static volatile Object sink;

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        four(); softPolicy(); beforeOom(); queue(); cost(); softCache();
    }

    // ① 네 가지 강도
    static void four() throws Exception {
        System.out.println("① 같은 크기 객체 네 개를 각각 강·소프트·약·팬텀 참조로만 붙잡고 System.gc() (힙 여유 넉넉)");
        ReferenceQueue<Object> q = new ReferenceQueue<>();
        Object strong = new byte[1024];
        SoftReference<Object> soft = new SoftReference<>(new byte[1024], q);
        WeakReference<Object> weak = new WeakReference<>(new byte[1024], q);
        PhantomReference<Object> phantom = new PhantomReference<>(new byte[1024], q);
        System.out.printf("   GC 전: strong=%s · soft.get()=%s · weak.get()=%s · phantom.get()=%s%n", strong != null, soft.get() != null, weak.get() != null, phantom.get() != null);
        System.gc(); Thread.sleep(100);
        System.out.printf("   GC 후: strong=%s · soft.get()=%s · weak.get()=%s · phantom.get()=%s%n", strong != null, soft.get() != null, weak.get() != null, phantom.get() != null);
        List<String> got = new ArrayList<>(); Reference<?> r;
        while ((r = q.remove(200)) != null) got.add(r == soft ? "soft" : r == weak ? "weak" : r == phantom ? "phantom" : "?");
        System.out.println("   큐에 들어온 참조: " + got + "   (강한 참조는 그대로)");
        sink = strong;
    }

    // ② 소프트 참조의 정책
    static void softPolicy() throws Exception {
        System.out.println("② 소프트 참조는 언제 비워지나 — 마지막 사용 뒤 경과 시간 vs '여유 MB × SoftRefLRUPolicyMSPerMB'");
        for (String[] c : new String[][] { { "기본 1000 ms/MB (여유 약 1 GiB → 약 17분)", "-Xmx1g" }, { "1 ms/MB (여유 약 1 GiB → 약 1초)", "-Xmx1g", "-XX:SoftRefLRUPolicyMSPerMB=1" },
                { "0 ms/MB (다음 GC에 바로)", "-Xmx1g", "-XX:SoftRefLRUPolicyMSPerMB=0" } }) {
            List<String> args = new ArrayList<>(Arrays.asList(c).subList(1, c.length));
            args.addAll(List.of("RefDemo", "softage"));
            System.out.printf("   %-40s %s%n", c[0], run(args.toArray(String[]::new)).get(0));
        }
    }

    // ③ OOM 직전
    static void beforeOom() throws Exception {
        System.out.println("③ 소프트 참조만 쥔 1 MiB 배열을 계속 만들면 (-Xmx64m) — OOM 대신 오래된 것부터 비워짐");
        List<String> out = run("-Xmx64m", "-Xlog:gc=info", "RefDemo", "fillsoft");
        int shown = 0, fulls = 0;
        for (String l : out) {
            if (l.contains("Pause Full")) { fulls++; if (shown++ < 2) System.out.println("   " + l.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", "")); }
            else if (!l.contains("[gc")) System.out.println("   " + l);
        }
        System.out.println("   (전체 GC는 모두 " + fulls + "번 — '그냥 전체 GC' → '소프트 참조까지 비우는 전체 GC'가 짝을 이룸)");
    }

    // ④ ReferenceQueue로 청소
    static void queue() throws Exception {
        System.out.println("④ ReferenceQueue로 '주인 잃은 메타데이터' 치우기 — 객체 10만 개에 약한 참조 + 별도 맵의 부가 정보");
        System.out.println("   " + run("-Xmx256m", "RefDemo", "queue").get(0));
    }

    // ⑤ 참조 처리 비용
    static void cost() throws Exception {
        System.out.println("⑤ GC의 참조 처리 비용 — 참조 객체 n개를 만든 뒤 System.gc() 한 번 (G1, -Xlog:gc+phases+ref=debug)");
        for (String n : new String[] { "0", "100000", "1000000" }) {
            Path log = Files.createTempFile("rf", ".log");
            run("-XX:+UseG1GC", "-Xmx1g", "-Xlog:gc+phases+ref=debug,gc=info:file=" + log, "RefDemo", "refs", n);
            List<String> ls = Files.readAllLines(log); int fullId = -1; String pause = "";
            for (String l : ls) { Matcher p = Pattern.compile("GC\\((\\d+)\\) Pause Full.* ([0-9.]+)ms").matcher(l); if (p.find()) { fullId = Integer.parseInt(p.group(1)); pause = p.group(2); break; } }
            String ref = "?", disc = "?";
            for (String l : ls) if (l.contains("GC(" + fullId + ")")) {
                Matcher m = Pattern.compile("Reference Processing: ([0-9.]+)ms").matcher(l); if (m.find()) ref = m.group(1);
                Matcher d = Pattern.compile("WeakReference Discovered: (\\d+)").matcher(l); if (d.find()) disc = d.group(1);
            }
            System.out.printf("   약한 참조 %,9d개 (가리키는 객체는 이미 쓰레기) → 전체 GC %s ms · 그중 참조 처리 %s ms (발견한 약한 참조 %s개)%n", Long.parseLong(n), pause, ref, disc);
        }
    }

    // ⑥ 소프트 참조 캐시의 함정
    static void softCache() throws Exception {
        System.out.println("⑥ 같은 조회 부하를 '소프트 참조 캐시'와 '크기 제한 LRU 캐시'로 (-Xmx512m, 값 하나 10 KiB, 키 10만 종류, 5초)");
        for (String kind : new String[] { "soft", "lru30000", "lru15000" }) {
            Path log = Files.createTempFile("sc", ".log");
            String res = run("-XX:+UseG1GC", "-Xmx512m", "-Xlog:gc=info:file=" + log, "RefDemo", "cache", kind).get(0);
            int young = 0, full = 0, conc = 0; double total = 0, max = 0;
            for (String l : Files.readAllLines(log)) {
                Matcher m = Pattern.compile("Pause (Young|Full|Remark|Cleanup).* ([0-9.]+)ms").matcher(l);
                if (m.find()) { total += Double.parseDouble(m.group(2)); max = Math.max(max, Double.parseDouble(m.group(2))); if (m.group(1).equals("Young")) young++; else if (m.group(1).equals("Full")) full++; }
                if (l.contains("Concurrent Mark Cycle") && l.endsWith("ms")) conc++;
            }
            System.out.printf("   %-14s %s · 젊은·혼합 GC %d번 · 동시 표시 %d번 · 전체 GC %d번 · 멈춤 합 %.0f ms · 가장 긴 멈춤 %.0f ms%n", kind.equals("soft") ? "소프트 참조" : kind.equals("lru30000") ? "LRU 3만 개" : "LRU 1만5천 개", res, young, conc, full, total, max);
        }
    }

    // ═════════════ 자식 JVM ═════════════
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "softage" -> {
                SoftReference<byte[]> s = new SoftReference<>(new byte[1024]);
                System.gc();
                boolean after0 = s.get() != null;                                            // get()이 '마지막 사용 시각'을 지금 GC 시계로 갱신
                Thread.sleep(3000);                                                          // 3초 동안 아무도 안 씀
                System.gc();                                                                 // GC 시계가 3초 뒤로 감
                System.gc();                                                                 // 이 GC가 '3초 안 쓴' 소프트 참조를 판정
                System.out.printf("곧바로 GC → %s · 3초 안 쓰고 GC → %s%n", after0 ? "남음" : "비워짐", s.get() != null ? "남음" : "비워짐");
            }
            case "fillsoft" -> {
                List<SoftReference<byte[]>> list = new ArrayList<>();
                for (int i = 0; i < 300; i++) list.add(new SoftReference<>(new byte[1 << 20]));
                int alive = 0, firstAlive = -1; for (int i = 0; i < list.size(); i++) if (list.get(i).get() != null) { alive++; if (firstAlive < 0) firstAlive = i; }
                System.out.printf("1 MiB짜리 300개(300 MiB)를 만들었는데 OOM 없음 · 지금 살아 있는 것 %d개 · 살아 있는 것 중 가장 오래된 번호 %d%n", alive, firstAlive);
                List<byte[]> strong = new ArrayList<>();
                int made = 0;
                try { for (int i = 0; i < 300; i++) { strong.add(new byte[1 << 20]); made++; } } catch (OutOfMemoryError e) { strong = null; list = null; System.out.println("강한 참조로 쥐면 " + (made + 1) + "개째에 OutOfMemoryError: " + e.getMessage()); }
            }
            case "queue" -> {
                ReferenceQueue<Object> q = new ReferenceQueue<>();
                Map<Reference<?>, String> meta = new HashMap<>();
                List<Object> owners = new ArrayList<>();
                for (int i = 0; i < 100_000; i++) { Object o = new Object(); owners.add(o); meta.put(new WeakReference<>(o, q), "부가정보-" + i); }
                owners.subList(0, 70_000).clear();                       // 7만 개의 주인이 사라짐
                System.gc(); Thread.sleep(200);
                int before = meta.size(), cleaned = 0; Reference<?> r;
                while ((r = q.poll()) != null) { meta.remove(r); cleaned++; }
                System.out.printf("맵 크기 %,d → 큐에서 꺼낸 참조 %,d개만큼 지움 → %,d (남은 주인 %,d개)%n", before, cleaned, meta.size(), owners.size());
            }
            case "refs" -> {
                int n = Integer.parseInt(a[1]); List<WeakReference<Object>> refs = new ArrayList<>(n);
                for (int i = 0; i < n; i++) refs.add(new WeakReference<>(new Object()));
                System.gc(); System.gc();
                sink = refs;
            }
            case "cache" -> {
                boolean soft = a[1].equals("soft"); Random rnd = new Random(1); int cap = soft ? 0 : Integer.parseInt(a[1].substring(3));
                Map<Integer, SoftReference<byte[]>> sc = new HashMap<>();
                LinkedHashMap<Integer, byte[]> lru = new LinkedHashMap<>(16, 0.75f, true) { protected boolean removeEldestEntry(Map.Entry<Integer, byte[]> e) { return size() > cap; } };
                long start = System.currentTimeMillis(), end = start + 5000, hits = 0, misses = 0; Object[] ring = new Object[2048]; int k = 0;
                long[] sh = new long[10], sm = new long[10];
                while (System.currentTimeMillis() < end) {
                    int slot = (int) Math.min(9, (System.currentTimeMillis() - start) / 500);
                    int key = (int) Math.min(99_999, Math.abs(rnd.nextGaussian() * 15_000));           // 인기 키에 몰리는 분포
                    byte[] v = soft ? (sc.containsKey(key) ? sc.get(key).get() : null) : lru.get(key);
                    if (v == null) { misses++; sm[slot]++; v = new byte[10 * 1024]; if (soft) sc.put(key, new SoftReference<>(v)); else lru.put(key, v); } else { hits++; sh[slot]++; }
                    for (int j = 0; j < 20; j++) ring[(k++) & 2047] = new byte[64];                 // 요청마다 생기는 쓰레기
                }
                StringBuilder per = new StringBuilder();
                for (int i = 0; i < 10; i++) per.append(String.format("%.0f ", sh[i] * 100.0 / Math.max(1, sh[i] + sm[i])));
                long live = 0; if (soft) { for (var r : sc.values()) if (r.get() != null) live++; } else live = lru.size();
                System.out.printf("조회 %,d번 · 적중률 %.1f%% · 끝날 때 캐시 %,d개 · 0.5초마다 적중률 [%s]%n", hits + misses, hits * 100.0 / (hits + misses), live, per.toString().trim());
            }
        }
    }
}
