import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;

/**
 * 18-04 스레드 덤프 읽는 법 — 한 JVM 안에 전형적인 스레드 상황(계산 중, 소켓 대기, 모니터 잡고 자기, 모니터 대기,
 * Object.wait, ReentrantLock 대기, 데드락 두 종류, 쉬는 스레드 풀, 가상 스레드)을 만든 뒤
 * jcmd로 자기 자신의 덤프를 떠서 장면마다 덤프가 어떻게 보이는지 뽑아 보여 줘요.
 *   javac -d out DumpLab.java && java -Dstdout.encoding=UTF-8 -cp out DumpLab
 */
public class DumpLab {
    static final String JCMD = Path.of(System.getProperty("java.home"), "bin", "jcmd").toString();
    static final String PID = String.valueOf(ProcessHandle.current().pid());
    static volatile long sink;

    static class Account { final String id; Account(String id) { this.id = id; } }      // 모니터로 쓸 객체(덤프에 클래스 이름이 보이게)
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
    static void await(CountDownLatch l) { try { l.await(); } catch (InterruptedException e) { } }

    static void transfer(Account from, Account to, CountDownLatch both) {             // 데드락 ①: synchronized 순서가 엇갈림
        synchronized (from) { both.countDown(); await(both); synchronized (to) { sink++; } }
    }
    static void transferLocks(Lock from, Lock to, CountDownLatch both) {               // 데드락 ②: ReentrantLock 순서가 엇갈림
        from.lock();
        try { both.countDown(); await(both); to.lock(); to.unlock(); } finally { from.unlock(); }
    }
    static long fib(int n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }

    public static void main(String[] a) throws Exception {
        // 1) 계산 중
        Thread.ofPlatform().name("busy-cpu").daemon().start(() -> { while (true) sink += fib(25); });
        // 2) 소켓 accept 대기 — RUNNABLE이지만 CPU는 안 씀
        ServerSocket ss = new ServerSocket(0);
        Thread.ofPlatform().name("io-accept").daemon().start(() -> { try { ss.accept(); } catch (IOException e) { } });
        // 3) 모니터를 잡고 잠듦 + 4) 그 모니터를 기다리는 스레드 둘
        Account shared = new Account("shared");
        CountDownLatch held = new CountDownLatch(1);
        Thread.ofPlatform().name("sync-holder").daemon().start(() -> { synchronized (shared) { held.countDown(); sleep(600_000); } });
        held.await();
        for (int i = 1; i <= 2; i++) Thread.ofPlatform().name("sync-waiter-" + i).daemon().start(() -> { synchronized (shared) { sink++; } });
        // 5) Object.wait — 잡았던 모니터를 내려놓고 기다림
        Object mailbox = new Object();
        Thread.ofPlatform().name("mail-wait").daemon().start(() -> { synchronized (mailbox) { try { mailbox.wait(); } catch (InterruptedException e) { } } });
        // 6) ReentrantLock 잡고 잠듦 + 기다리는 스레드
        ReentrantLock rl = new ReentrantLock();
        CountDownLatch rlHeld = new CountDownLatch(1);
        Thread.ofPlatform().name("lock-holder").daemon().start(() -> { rl.lock(); rlHeld.countDown(); sleep(600_000); });
        rlHeld.await();
        Thread.ofPlatform().name("lock-waiter").daemon().start(() -> { rl.lock(); rl.unlock(); });
        // 7) 데드락 두 종류
        Account acc1 = new Account("A-100"), acc2 = new Account("B-200");
        CountDownLatch d1 = new CountDownLatch(2);
        Thread.ofPlatform().name("transfer-1").daemon().start(() -> transfer(acc1, acc2, d1));
        Thread.ofPlatform().name("transfer-2").daemon().start(() -> transfer(acc2, acc1, d1));
        ReentrantLock l1 = new ReentrantLock(), l2 = new ReentrantLock();
        CountDownLatch d2 = new CountDownLatch(2);
        Thread.ofPlatform().name("rl-dead-1").daemon().start(() -> transferLocks(l1, l2, d2));
        Thread.ofPlatform().name("rl-dead-2").daemon().start(() -> transferLocks(l2, l1, d2));
        // 8) 일이 없는 스레드 풀
        ExecutorService pool = Executors.newFixedThreadPool(2, r -> Thread.ofPlatform().name("pool-worker-", 1).daemon().unstarted(r));
        for (int i = 0; i < 2; i++) pool.submit(() -> sink++);
        // 9) 가상 스레드 1,000개(잠듦) + 계산 중인 가상 스레드 1개
        for (int i = 0; i < 1000; i++) Thread.ofVirtual().name("vt-sleep-" + i).start(() -> sleep(600_000));
        Thread.ofVirtual().name("vt-busy").start(() -> { while (true) sink += fib(20); });

        Thread.sleep(1500);
        List<String> d = jcmd("Thread.print", "-l");
        Map<String, List<String>> blocks = parse(d);
        System.out.printf("① jcmd <pid> Thread.print -l — %,d줄, 스레드 블록 %d개%n", d.size(), blocks.size());
        System.out.println("   머리말: " + d.subList(0, 3).stream().map(String::trim).filter(s -> !s.isEmpty()).toList());
        Map<String, Long> states = blocks.values().stream().map(b -> b.stream().filter(l -> l.contains("java.lang.Thread.State:")).findFirst().map(l -> l.trim().replace("java.lang.Thread.State: ", "")).orElse("(JVM 내부 스레드)"))
                .collect(Collectors.groupingBy(s -> s, TreeMap::new, Collectors.counting()));
        System.out.println("   상태별: " + states);
        System.out.println("   JVM 내부 스레드: " + blocks.entrySet().stream().filter(e -> e.getValue().stream().noneMatch(l -> l.contains("java.lang.Thread.State:"))).map(Map.Entry::getKey).toList());
        System.out.println("   JDK가 만든 자바 스레드:");
        blocks.forEach((n, b) -> { if (List.of("Reference Handler", "Finalizer", "Signal Dispatcher", "Common-Cleaner", "Notification Thread", "Attach Listener", "main").contains(n) || n.startsWith("ForkJoinPool"))
            System.out.printf("     %-30s %s · 맨 위 %s%n", n, b.stream().filter(l -> l.contains("java.lang.Thread.State:")).findFirst().map(l -> l.trim().substring(24)).orElse(""), top(b)); });

        System.out.println("\n② 장면별 덤프");
        for (String n : List.of("busy-cpu", "io-accept", "sync-holder", "sync-waiter-1", "mail-wait", "lock-holder", "lock-waiter", "pool-worker-1")) show(n, blocks.get(n));

        System.out.println("\n③ 데드락 — 덤프 끝의 자동 탐지");
        int at = -1;
        for (int i = 0; i < d.size(); i++) if (d.get(i).startsWith("Found") && d.get(i).contains("deadlock")) at = i;
        int start = IntStream.range(0, d.size()).filter(i -> d.get(i).startsWith("Found one Java-level deadlock")).findFirst().orElse(-1);
        if (start >= 0) d.subList(start, d.size()).stream().filter(l -> !l.isBlank() && !l.startsWith("\tat ") && !l.startsWith("        at ")).limit(26).forEach(l -> System.out.println("   " + l));
        if (at >= 0) System.out.println("   … " + d.get(at));

        System.out.println("\n④ 같은 스레드를 두 번 — cpu= 차이로 CPU 사용률, 맨 위 프레임 변화");
        long t0 = System.nanoTime();
        Map<String, List<String>> b1 = parse(jcmd("Thread.print"));
        Thread.sleep(2000);
        Map<String, List<String>> b2 = parse(jcmd("Thread.print"));
        double wall = (System.nanoTime() - t0) / 1e6;
        for (String n : List.of("busy-cpu", "io-accept", "sync-holder", "ForkJoinPool-1-worker-1", "ForkJoinPool-1-worker-2")) {
            if (b1.get(n) == null || b2.get(n) == null) continue;
            double c1 = cpu(b1.get(n)), c2 = cpu(b2.get(n));
            System.out.printf("   %-24s cpu %8.1f → %8.1f ms (+%6.1f ms, 약 %3.0f%%) · 맨 위 %s → %s%n", n, c1, c2, c2 - c1, (c2 - c1) * 100 / wall, top(b1.get(n)), top(b2.get(n)));
        }

        System.out.println("\n⑤ nid = 운영체제 스레드 id — top -H / ps -L 와 맞추기");
        for (String n : List.of("busy-cpu", "sync-holder")) {
            String nid = blocks.get(n).get(0).replaceAll(".* nid=(\\S+) .*", "$1");
            String comm = Files.readString(Path.of("/proc/" + PID + "/task/" + nid + "/comm")).trim();
            System.out.printf("   %-12s nid=%s → /proc/%s/task/%s/comm = \"%s\"%n", n, nid, "<pid>", nid, comm);
        }
        Process ps = new ProcessBuilder("ps", "-L", "-o", "tid,pcpu,comm", "-p", PID).redirectErrorStream(true).start();
        List<String> all = new String(ps.getInputStream().readAllBytes()).lines().toList();
        List<String> pl = new ArrayList<>(List.of(all.get(0)));
        pl.addAll(all.stream().skip(1).sorted(Comparator.comparingDouble((String l) -> Double.parseDouble(l.trim().split("\\s+")[1])).reversed()).limit(5).toList());
        System.out.printf("   ps -L -o tid,pcpu,comm -p <pid> (스레드 %d개 중 CPU 상위 5):%n", all.size() - 1);
        pl.forEach(l -> System.out.println("     " + l));

        System.out.println("\n⑥ 가상 스레드 — Thread.print에는 지금 올라탄 것만(#번호로), Thread.dump_to_file에는 모두");
        System.out.printf("   Thread.print 속 'vt-' 이름: %d개 · 'Carrying virtual thread' 줄: %s%n", d.stream().filter(l -> l.contains("\"vt-")).count(),
                d.stream().filter(l -> l.contains("Carrying virtual thread") || l.contains("Mounted virtual thread")).map(String::trim).toList());
        Path txt = Path.of("/tmp/dumplab-threads.txt"), json = Path.of("/tmp/dumplab-threads.json");
        Files.deleteIfExists(txt); Files.deleteIfExists(json);
        jcmd("Thread.dump_to_file", txt.toString());
        jcmd("Thread.dump_to_file", "-format=json", json.toString());
        List<String> tl = Files.readAllLines(txt);
        String js = Files.readString(json);
        System.out.printf("   Thread.dump_to_file(텍스트) %,d줄 · 'vt-sleep-' 스레드 %d개 · 'vt-busy' %d개%n", tl.size(), tl.stream().filter(l -> l.matches("#\\d+ \"vt-sleep-\\d+\" virtual.*")).count(), tl.stream().filter(l -> l.contains("\"vt-busy\"")).count());
        int vi = IntStream.range(0, tl.size()).filter(i -> tl.get(i).contains("\"vt-sleep-0\"")).findFirst().orElse(0);
        tl.subList(vi, Math.min(vi + 7, tl.size())).forEach(l -> System.out.println("     " + l));
        System.out.printf("   JSON %,d B · \"threadContainers\" %d개 · \"tid\" %,d개%n", js.length(), count(js, "\"container\""), count(js, "\"tid\""));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"container\": \"([^\"]+)\"").matcher(js);
        Set<String> cs = new LinkedHashSet<>();
        while (m.find()) cs.add(m.group(1));
        System.out.println("   컨테이너: " + cs);
        Files.deleteIfExists(txt); Files.deleteIfExists(json);
        System.exit(0);
    }

    static int count(String s, String sub) { int c = 0, i = 0; while ((i = s.indexOf(sub, i)) >= 0) { c++; i += sub.length(); } return c; }
    static double cpu(List<String> b) { return Double.parseDouble(b.get(0).replaceAll(".* cpu=([0-9.]+)ms.*", "$1")); }
    static String top(List<String> b) { return b.stream().filter(l -> l.trim().startsWith("at ")).findFirst().map(l -> l.trim().substring(3).replaceAll("\\(.*", "")).orElse("-"); }

    static List<String> jcmd(String... cmd) throws Exception {
        List<String> c = new ArrayList<>(List.of(JCMD, PID));
        c.addAll(List.of(cmd));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static Map<String, List<String>> parse(List<String> d) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        List<String> cur = null;
        for (String l : d) {
            if (l.startsWith("JNI global") || l.startsWith("Found")) break;
            if (l.startsWith("\"")) { cur = new ArrayList<>(); m.put(l.substring(1, l.indexOf('"', 1)), cur); }
            if (cur != null) { if (l.isBlank() && !cur.isEmpty() && cur.get(cur.size() - 1).isBlank()) cur = null; else cur.add(l); }
        }
        return m;
    }
    static void show(String name, List<String> b) {
        if (b == null) { System.out.println("   (" + name + " 없음)"); return; }
        System.out.println("   ── " + name);
        String head = b.get(0).replaceAll(" tid=0x[0-9a-f]+", "").replaceAll(" \\[0x[0-9a-f]+\\]", "").replaceAll(" os_prio=\\d+", "");
        System.out.println("     " + head);
        int ats = 0;
        for (String l : b.subList(1, b.size())) {
            String t = l.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("at ")) { if (++ats > 4) continue; }
            else if (!(t.startsWith("-") || t.startsWith("java.lang.Thread.State") || t.startsWith("Locked ownable"))) continue;
            System.out.println("       " + t);
        }
    }
}
