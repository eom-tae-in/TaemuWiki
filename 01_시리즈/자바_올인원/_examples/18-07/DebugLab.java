import com.sun.jdi.*;
import com.sun.jdi.connect.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.tools.*;

/**
 * 18-07 디버깅 심화 — 디버거가 붙은 JVM은 얼마나 느려지나(JDWP 에이전트만 / 붙기만 / 조건부 브레이크포인트 /
 * 에이전트 쪽 필터 / 메서드 진입 이벤트), HotSwap으로 실행 중에 메서드 바꾸기와 그 한계, jdb 대화, JDWP 포트가 어디에 열리나.
 *   javac -g -d out DebugLab.java && java -Dstdout.encoding=UTF-8 -cp out DebugLab
 */
public class DebugLab {
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");
    static final String CP = System.getProperty("java.class.path");

    static int freePort() throws IOException { try (ServerSocket s = new ServerSocket(0)) { return s.getLocalPort(); } }

    record Target(Process p, BlockingQueue<String> lines, int port) {
        double rate(int n) throws InterruptedException {                 // RATE 줄 n개의 평균(첫 줄은 버림)
            lines.clear();
            take("RATE");
            double s = 0;
            for (int i = 0; i < n; i++) s += Double.parseDouble(take("RATE").split(" ")[1]);
            return s / n;
        }
        String take(String prefix) throws InterruptedException {
            while (true) { String l = lines.poll(20, TimeUnit.SECONDS); if (l == null) throw new IllegalStateException("시간 초과: " + prefix); if (l.startsWith(prefix)) return l; }
        }
        void stop() throws InterruptedException { p.destroy(); p.waitFor(); }
    }
    static Target launch(String agent) throws Exception {
        int port = freePort();
        List<String> c = new ArrayList<>(List.of(BIN.resolve("java").toString()));
        if (agent != null) c.add(agent.replace("PORT", String.valueOf(port)));
        c.addAll(List.of("-cp", CP, "Shop"));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        BlockingQueue<String> q = new LinkedBlockingQueue<>();
        Thread.ofPlatform().daemon().start(() -> {
            try (var r = new BufferedReader(new InputStreamReader(p.getInputStream()))) { String l; while ((l = r.readLine()) != null) q.add(l); } catch (IOException e) { }
        });
        return new Target(p, q, port);
    }
    static VirtualMachine attach(int port) throws Exception {
        AttachingConnector ac = Bootstrap.virtualMachineManager().attachingConnectors().stream().filter(x -> x.name().equals("com.sun.jdi.SocketAttach")).findFirst().orElseThrow();
        Map<String, Connector.Argument> args = ac.defaultArguments();
        args.get("hostname").setValue("127.0.0.1");
        args.get("port").setValue(String.valueOf(port));
        for (int i = 0; ; i++) {
            try { return ac.attach(args); } catch (IOException e) { if (i > 50) throw e; Thread.sleep(100); }
        }
    }
    static Location stepLine(VirtualMachine vm) {
        ReferenceType t = vm.classesByName("Shop").get(0);
        try { return t.methodsByName("step").get(0).allLineLocations().get(0); } catch (AbsentInformationException e) { throw new RuntimeException(e); }
    }

    public static void main(String[] a) throws Exception {
        String agent = "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:PORT";

        System.out.println("① 얼마나 느려지나 — Shop.step()을 초당 몇 번 부르나 (0.5초 측정 3번 평균)");
        Target t0 = launch(null);
        double base = t0.rate(3);
        t0.stop();
        System.out.printf("   %-52s %,14.0f /초%n", "디버그 에이전트 없음", base);
        Target t = launch(agent);
        System.out.println("   (대상 첫 줄: " + t.take("Listening") + ")");
        line("JDWP 에이전트만 (디버거 안 붙음)", t.rate(3), base);
        VirtualMachine vm = attach(t.port());
        line("디버거가 붙음 (요청 없음)", t.rate(3), base);
        Location loc = stepLine(vm);
        System.out.println("   브레이크포인트 위치: " + loc.declaringType().name() + "." + loc.method().name() + " " + loc.sourceName() + ":" + loc.lineNumber());

        // (가) 디버거 쪽 조건: 멈출 때마다 i를 읽어 보고 아니면 다시 진행
        BreakpointRequest bp = vm.eventRequestManager().createBreakpointRequest(loc);
        bp.setSuspendPolicy(EventRequest.SUSPEND_EVENT_THREAD);
        long[] hits = { 0 }, matched = { 0 };
        Thread pump = Thread.ofPlatform().daemon().start(() -> {
            try {
                while (true) {
                    EventSet es = vm.eventQueue().remove();
                    for (Event ev : es) {
                        if (ev instanceof BreakpointEvent be) {
                            hits[0]++;
                            StackFrame f = be.thread().frame(0);
                            int i = ((IntegerValue) f.getValue(f.visibleVariableByName("i"))).value();
                            if (i == 999) matched[0]++;                      // 조건: i == 999
                        }
                    }
                    es.resume();
                }
            } catch (Exception e) { }
        });
        bp.enable();
        long h0 = hits[0];
        long s0 = System.nanoTime();
        double r = t.rate(3);
        double secs = (System.nanoTime() - s0) / 1e9;
        line("조건부 브레이크포인트 (조건을 디버거가 검사: i == 999)", r, base);
        System.out.printf("   %-52s 멈춤 %,d번 (초당 %,.0f번) · 조건 맞음 %,d번%n", "", hits[0] - h0, (hits[0] - h0) / secs, matched[0]);
        bp.disable();
        vm.eventRequestManager().deleteEventRequest(bp);
        Thread.sleep(300);
        line("브레이크포인트 지운 뒤", t.rate(3), base);

        // (나) 에이전트 쪽 필터: 1억 번째에야 알림 → 왕복은 없지만 브레이크포인트는 걸려 있음
        BreakpointRequest bp2 = vm.eventRequestManager().createBreakpointRequest(loc);
        bp2.addCountFilter(100_000_000);
        bp2.enable();
        line("브레이크포인트 + 에이전트 쪽 횟수 필터(1억 번째)", t.rate(3), base);
        vm.eventRequestManager().deleteEventRequest(bp2);
        Thread.sleep(300);

        // (다) 메서드 진입 이벤트: Shop 클래스만 걸러도 모든 메서드가 이벤트를 내야 함
        MethodEntryRequest me = vm.eventRequestManager().createMethodEntryRequest();
        me.addClassFilter("Shop");
        me.addCountFilter(1_000_000_000);
        me.enable();
        line("메서드 진입 이벤트(Shop만 걸러도)", t.rate(3), base);
        vm.eventRequestManager().deleteEventRequest(me);
        Thread.sleep(500);
        line("지운 뒤", t.rate(3), base);
        Thread.sleep(3000);
        line("지운 뒤 3초 더 지나서", t.rate(3), base);

        System.out.println("\n② HotSwap — 실행 중에 factor()의 몸통 바꾸기, 그리고 메서드 추가 시도");
        System.out.println("   바꾸기 전: " + t.take("RATE"));
        Map<ReferenceType, byte[]> m = new HashMap<>();
        ReferenceType shop = vm.classesByName("Shop").get(0);
        System.out.println("   canRedefineClasses=" + vm.canRedefineClasses() + " · canAddMethod=" + vm.canAddMethod() + " · canUnrestrictedlyRedefineClasses=" + vm.canUnrestrictedlyRedefineClasses());
        m.put(shop, compileShop("return 2;", "return 3;", ""));
        vm.redefineClasses(m);
        t.lines().clear();
        t.take("RATE");
        System.out.println("   몸통만 바꾼 뒤: " + t.take("RATE"));
        m.put(shop, compileShop("return 2;", "return 3;", "    static int extra() { return 7; }\n"));
        try { vm.redefineClasses(m); System.out.println("   메서드 추가: 성공?!"); }
        catch (UnsupportedOperationException e) { System.out.println("   메서드 추가 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        m.put(shop, compileShop("static volatile long sink;", "static volatile long sink; static int added;", ""));
        try { vm.redefineClasses(m); System.out.println("   필드 추가: 성공?!"); }
        catch (UnsupportedOperationException e) { System.out.println("   필드 추가 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        vm.dispose();
        t.stop();

        System.out.println("\n③ jdb — 명령줄 디버거로 붙어서 멈추고, 보고, 바꾸고, 계속");
        Target t3 = launch(agent);
        t3.take("Listening");
        jdb(t3.port());
        t3.stop();

        System.out.println("\n④ JDWP 포트는 어디에 열리나 (/proc/net/tcp의 LISTEN 주소)");
        for (String ad : new String[] { "address=PORT", "address=127.0.0.1:PORT", "address=0.0.0.0:PORT", "address=*:PORT" }) {
            Target tt = launch("-agentlib:jdwp=transport=dt_socket,server=y,suspend=n," + ad);
            String first = null;
            for (int i = 0; i < 50 && first == null; i++) {
                String l = tt.lines().poll(100, TimeUnit.MILLISECONDS);
                if (l != null && (l.startsWith("Listening") || l.startsWith("ERROR"))) first = l;
            }
            System.out.printf("   %-24s → %s · 듣는 주소: %s%n", ad.replace("PORT", "<포트>"), String.valueOf(first).replace(String.valueOf(tt.port()), "<포트>"), listenAddr(tt.port()));
            tt.stop();
        }
    }
    static void line(String label, double r, double base) { System.out.printf("   %-52s %,14.0f /초 (%5.1f%%)%n", label, r, r * 100 / base); }

    static String listenAddr(int port) throws IOException {
        List<String> res = new ArrayList<>();
        for (String f : new String[] { "/proc/net/tcp", "/proc/net/tcp6" }) {
            if (!Files.exists(Path.of(f))) continue;
            for (String l : Files.readAllLines(Path.of(f))) {
                String[] c = l.trim().split("\\s+");
                if (c.length < 4 || !c[3].equals("0A")) continue;                    // 0A = LISTEN
                String[] la = c[1].split(":");
                if (Integer.parseInt(la[1], 16) != port) continue;
                String h = la[0];
                if (h.length() == 8) res.add(String.format("%d.%d.%d.%d", Integer.parseInt(h.substring(6, 8), 16), Integer.parseInt(h.substring(4, 6), 16), Integer.parseInt(h.substring(2, 4), 16), Integer.parseInt(h.substring(0, 2), 16)));
                else res.add(h.equals("00000000000000000000000000000000") ? "[::] (모든 주소)" : "IPv6 " + h);
            }
        }
        return res.isEmpty() ? "(없음)" : String.join(", ", res).replace("0.0.0.0", "0.0.0.0 (모든 주소)");
    }

    static byte[] compileShop(String from, String to, String addMember) throws Exception {
        String src = Files.readString(Path.of(System.getProperty("lab.src", "DebugLab.java")));
        String shopSrc = src.substring(src.lastIndexOf("\nclass Shop {") + 1);
        shopSrc = shopSrc.replace(from, to);
        if (!addMember.isEmpty()) shopSrc = shopSrc.replace("class Shop {\n", "class Shop {\n" + addMember);
        Path dir = Files.createTempDirectory("hotswap");
        Files.writeString(dir.resolve("Shop.java"), shopSrc);
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        int rc = jc.run(null, null, null, "-g", "-d", dir.toString(), dir.resolve("Shop.java").toString());
        if (rc != 0) throw new IllegalStateException("컴파일 실패");
        byte[] b = Files.readAllBytes(dir.resolve("Shop.class"));
        Files.delete(dir.resolve("Shop.class")); Files.delete(dir.resolve("Shop.java")); Files.delete(dir);
        return b;
    }

    static void jdb(int port) throws Exception {
        Process p = new ProcessBuilder(BIN.resolve("jdb").toString(), "-attach", "127.0.0.1:" + port).redirectErrorStream(true).start();
        BlockingQueue<String> out = new LinkedBlockingQueue<>();
        Thread.ofPlatform().daemon().start(() -> {
            try (var r = new InputStreamReader(p.getInputStream())) {
                StringBuilder sb = new StringBuilder(); int ch;
                while ((ch = r.read()) != -1) { if (ch == '\n') { out.add(sb.toString()); sb.setLength(0); } else sb.append((char) ch); }
            } catch (IOException e) { }
        });
        Writer w = new OutputStreamWriter(p.getOutputStream());
        String[] cmds = { "stop in Shop.factor", "where", "up", "locals", "print acc", "set i = 998", "locals", "clear Shop.factor", "threads", "cont", "exit" };
        Thread.sleep(1200);
        drain(out, "");
        for (String c : cmds) {
            w.write(c + "\n"); w.flush();
            Thread.sleep(c.startsWith("stop") ? 1500 : 500);
            drain(out, c);
        }
        p.waitFor(5, TimeUnit.SECONDS);
        p.destroy();
    }
    static void drain(BlockingQueue<String> q, String cmd) {
        List<String> ls = new ArrayList<>();
        q.drainTo(ls);
        if (!cmd.isEmpty()) System.out.println("   > " + cmd);
        ls.stream().map(l -> l.replaceAll("^(> )+", "").replaceAll("^\\S+\\[\\d+\\] ", "")).filter(l -> !l.isBlank() && !l.startsWith("Picked up") && !l.startsWith("RATE"))
                .limit(14).forEach(l -> System.out.println("     " + (l.length() > 120 ? l.substring(0, 120) + "…" : l)));
    }
}

class Shop {
    static volatile long sink;
    static int factor() { return 2; }
    static long step(long acc, int i) {
        long x = acc + (long) i * factor();
        return x ^ (x >>> 3);
    }
    public static void main(String[] a) throws Exception {
        long acc = 0, n = 0, last = System.nanoTime();
        while (true) {
            for (int i = 0; i < 1000; i++) acc = step(acc, i);
            n += 1000;
            long now = System.nanoTime();
            if (now - last > 500_000_000L) {
                System.out.println("RATE " + (n * 1_000_000_000L / (now - last)) + " factor=" + factor() + " acc=" + (acc & 0xFFFF));
                n = 0;
                last = now;
                sink = acc;
            }
        }
    }
}
