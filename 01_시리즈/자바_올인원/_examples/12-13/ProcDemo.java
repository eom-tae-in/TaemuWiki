import java.io.*;
import java.lang.ProcessBuilder.Redirect;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * 12-13 콘솔과 프로세스 실습 ①~⑨ (리눅스 기준, ③은 script 명령으로 가짜 터미널을 만들어요)
 */
public class ProcDemo {
    static final String CP = System.getProperty("java.class.path");

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && Character.isLetter(args[0].charAt(0))) { child(args); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) printSpeed();
        if (only.isEmpty() || only.contains("2")) interleave();
        if (only.isEmpty() || only.contains("3")) console();
        if (only.isEmpty() || only.contains("4")) readln();
        if (only.isEmpty() || only.contains("5")) pipeDeadlock();
        if (only.isEmpty() || only.contains("6")) tokenize();
        if (only.isEmpty() || only.contains("7")) exitAndSignals();
        if (only.isEmpty() || only.contains("8")) orphans();
        if (only.isEmpty() || only.contains("9")) pipeline();
    }

    static ProcessBuilder java(String... a) {
        List<String> cmd = new ArrayList<>(List.of("java", "-Dstdout.encoding=UTF-8", "-cp", CP, "ProcDemo"));
        cmd.addAll(List.of(a));
        return new ProcessBuilder(cmd);
    }

    static String run(ProcessBuilder pb) throws Exception {
        Process p = pb.redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).reduce((x, y) -> x + "\n" + y).orElse("");
    }

    // ── 자식 프로세스 역할 ───────────────────────────────────────────────
    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "spam" -> {                                                   // ①: strace로 write 횟수를 셀 때도 씀
                int n = Integer.parseInt(a[2]);
                switch (a[1]) {
                    case "println" -> { for (int i = 0; i < n; i++) System.out.println("line " + i); }
                    case "print" -> { for (int i = 0; i < n; i++) System.out.print('x'); System.out.println(); }
                    case "buffered" -> {
                        BufferedWriter w = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(FileDescriptor.out), StandardCharsets.UTF_8), 1 << 16);
                        for (int i = 0; i < n; i++) { w.write("line " + i); w.newLine(); }
                        w.flush();
                    }
                    case "err" -> { for (int i = 0; i < n; i++) System.err.println("line " + i); }
                }
            }
            case "interleave" -> { System.out.print("A"); System.err.println("B"); System.out.println("C"); }
            case "interleave2" -> {
                PrintWriter pw = new PrintWriter(System.out);                   // 자동 flush 없는 PrintWriter로 감쌈
                pw.println("A"); System.err.println("B"); pw.println("C"); pw.flush();
            }
            case "console" -> {
                Console c = System.console();
                System.out.println("System.console() = " + (c == null ? "null" : "있음, isTerminal() = " + c.isTerminal())
                        + " · stdin.encoding = " + System.getProperty("stdin.encoding") + " · stdout.encoding = " + System.getProperty("stdout.encoding"));
            }
            case "readln" -> {
                String s = IO.readln();
                System.out.println("stdin.encoding = " + System.getProperty("stdin.encoding") + " → IO.readln() = \"" + s + "\" (글자 " + s.length() + "개)");
            }
            case "writer" -> {                                                 // ⑤: 1 KiB씩 쓰며 얼마나 썼는지 파일에 기록
                byte[] chunk = new byte[1024];
                Arrays.fill(chunk, (byte) 'z');
                long total = 0;
                Path log = Path.of(a[1]);
                while (total < (1 << 20)) {
                    System.out.write(chunk);
                    System.out.flush();
                    total += chunk.length;
                    Files.writeString(log, Long.toString(total));
                }
            }
            case "hook" -> {                                                   // ⑦: 종료 훅이 도는지
                Path marker = Path.of(a[1]);
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try { Files.writeString(marker, "hook ran"); } catch (IOException e) { }
                }));
                System.out.println("ready");
                Thread.sleep(60_000);
            }
            case "exit" -> System.exit(Integer.parseInt(a[1]));
        }
    }

    // ① System.out 출력 속도 — println 100만 번
    static void printSpeed() throws Exception {
        System.out.println("① 출력 100만 줄을 /dev/null로 (자식 JVM, 각 두 번):");
        for (String mode : new String[]{"println", "buffered"}) {
            List<Long> times = new ArrayList<>();
            for (int r = 0; r < 2; r++) {
                long t = System.nanoTime();
                java("spam", mode, "1000000").redirectOutput(Redirect.DISCARD).start().waitFor();
                times.add((System.nanoTime() - t) / 1_000_000);
            }
            System.out.println("   " + (mode.equals("println") ? "System.out.println" : "BufferedWriter(64 KiB)") + " → 프로세스 전체 " + times + " ms");
        }
    }

    // ② out과 err를 한 곳으로 모으면
    static void interleave() throws Exception {
        String out = run(java("interleave"));
        System.out.println("② System.out.print(A) → System.err.println(B) → System.out.println(C), 둘을 한 파이프로 → " + out.replace("\n", "⏎"));
        out = run(java("interleave2"));
        System.out.println("   new PrintWriter(System.out)으로 A, System.err로 B, PrintWriter로 C 뒤 flush → " + out.replace("\n", "⏎"));
    }

    // ③ System.console() — 파이프일 때와 터미널일 때
    static void console() throws Exception {
        System.out.println("③ 파이프로 실행: " + run(java("console")));
        String cmd = "java -Dstdout.encoding=UTF-8 -cp " + CP + " ProcDemo console";
        String tty = run(new ProcessBuilder("script", "-qc", cmd, "/dev/null"));
        System.out.println("   가짜 터미널(script)로 실행: " + tty.replace("\r", ""));
    }

    // ④ IO.readln과 stdin.encoding
    static void readln() throws Exception {
        for (String[] env : new String[][]{{"LANG 없음", ""}, {"LANG=C.UTF-8", "C.UTF-8"}, {"LANG 없음 + -Dstdin.encoding=UTF-8", "-"}}) {
            ProcessBuilder pb = env[1].equals("-") ? new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-Dstdin.encoding=UTF-8", "-cp", CP, "ProcDemo", "readln")
                                                   : java("readln");
            pb.environment().remove("LANG"); pb.environment().remove("LC_ALL");
            if (!env[1].isEmpty() && !env[1].equals("-")) pb.environment().put("LANG", env[1]);
            Process p = pb.redirectErrorStream(true).start();
            try (OutputStream in = p.getOutputStream()) { in.write("안녕 자바\n".getBytes(StandardCharsets.UTF_8)); }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("Picked")).findFirst().orElse("");
            p.waitFor();
            System.out.println((env[0].startsWith("LANG 없음 ") ? "   " : env[0].equals("LANG 없음") ? "④ " : "   ") + String.format("%-30s", env[0]) + " " + out);
        }
    }

    // ⑤ 자식의 출력을 안 읽고 waitFor()만 하면
    static void pipeDeadlock() throws Exception {
        Path log = Files.createTempFile("written", ".txt");
        Process p = java("writer", log.toString()).start();                  // stdout은 파이프, 아무도 안 읽음
        boolean done = p.waitFor(2, TimeUnit.SECONDS);
        String written = Files.readString(log);
        System.out.println("⑤ 1 MiB를 쓰는 자식, 출력을 안 읽고 waitFor(2초) → 끝남? " + done + " · 자식이 쓴 양 " + written + "바이트에서 멈춤");
        long t = System.nanoTime();
        long drained = p.getInputStream().transferTo(OutputStream.nullOutputStream());
        p.waitFor();
        System.out.printf("   출력을 읽기 시작하자 %d ms 만에 끝남 (읽은 양 %,d바이트, 종료 코드 %d)%n", (System.nanoTime() - t) / 1_000_000, drained, p.exitValue());
        Files.delete(log);
    }

    // ⑥ 명령을 문자열 하나로 주면
    static void tokenize() throws Exception {
        Path dir = Files.createDirectories(Path.of("data", "my dir"));
        Files.writeString(dir.resolve("a.txt"), "hi");
        @SuppressWarnings("deprecation")
        Process p1 = Runtime.getRuntime().exec("ls '" + dir.toAbsolutePath() + "'");
        String r1 = new String(p1.getErrorStream().readAllBytes()).trim();
        p1.waitFor();
        String r2 = run(new ProcessBuilder("ls", dir.toAbsolutePath().toString())).trim();
        String r3 = run(new ProcessBuilder("echo", "$HOME", "|", "wc", "*.txt")).trim();
        String r4 = run(new ProcessBuilder("sh", "-c", "echo $HOME | wc -c")).trim();
        System.out.println("⑥ Runtime.exec(\"ls '/…/my dir'\") → 종료 " + p1.exitValue() + ", " + r1.replace(dir.toAbsolutePath().getParent().toString(), "…"));
        System.out.println("   new ProcessBuilder(\"ls\", \"/…/my dir\") → " + r2);
        System.out.println("   new ProcessBuilder(\"echo\", \"$HOME\", \"|\", \"wc\", \"*.txt\") → " + r3 + "   (셸이 없으니 $·|·*가 그냥 글자)");
        System.out.println("   new ProcessBuilder(\"sh\", \"-c\", \"echo $HOME | wc -c\") → " + r4);
    }

    // ⑦ 종료 코드와 신호, 종료 훅
    static void exitAndSignals() throws Exception {
        Process e = java("exit", "3").start();
        System.out.print("⑦ System.exit(3) → 종료 코드 " + e.waitFor());
        for (boolean forcibly : new boolean[]{false, true}) {
            Path marker = Files.createTempFile("hook", ".txt");
            Files.delete(marker);
            Process p = java("hook", marker.toString()).start();
            new BufferedReader(new InputStreamReader(p.getInputStream())).readLine();      // "ready"까지 기다림
            if (forcibly) p.destroyForcibly(); else p.destroy();
            int code = p.waitFor();
            System.out.print((forcibly ? " · destroyForcibly() → 종료 코드 " : " · destroy() → 종료 코드 ") + code + ", 종료 훅 " + (Files.exists(marker) ? "실행됨" : "안 됨"));
            Files.deleteIfExists(marker);
        }
        System.out.println();
    }

    // ⑧ 부모만 죽이면 손자는?
    static void orphans() throws Exception {
        Process p = new ProcessBuilder("sh", "-c", "sleep 30 & sleep 30; wait").start();
        Thread.sleep(300);
        List<ProcessHandle> kids = p.descendants().toList();
        ProcessHandle.Info info = p.info();
        System.out.println("⑧ sh(pid " + p.pid() + ")의 자손 " + kids.size() + "개 " + kids.stream().map(h -> h.pid() + ":" + h.info().command().orElse("?").replaceAll(".*/", "")).toList()
                + " · info: " + info.command().orElse("?") + " " + info.arguments().map(Arrays::toString).orElse(""));
        CompletableFuture<ProcessHandle> exit = p.toHandle().onExit();
        long t = System.nanoTime();
        p.destroy();
        exit.get(2, TimeUnit.SECONDS);
        System.out.printf("   부모 sh에 destroy() → onExit 완료 %.1f ms · 자손 살아 있음? %s%n", (System.nanoTime() - t) / 1e6,
                kids.stream().map(k -> k.pid() + "=" + k.isAlive()).toList());
        Thread.sleep(500);
        System.out.println("   0.5초 뒤에도 → " + kids.stream().map(k -> k.pid() + "=" + k.isAlive() + "(부모 " + k.parent().map(ProcessHandle::pid).orElse(-1L) + ")").toList());
        long t2 = System.nanoTime();
        kids.forEach(ProcessHandle::destroy);
        CompletableFuture.allOf(kids.stream().map(ProcessHandle::onExit).toArray(CompletableFuture[]::new)).get(5, TimeUnit.SECONDS);
        System.out.printf("   자손에게도 destroy() → %.0f ms 뒤 모두 종료 %s%n", (System.nanoTime() - t2) / 1e6, kids.stream().map(k -> k.pid() + "=" + k.isAlive()).toList());
    }

    // ⑨ 파이프라인 — 셸 없이 a | b | c
    static void pipeline() throws Exception {
        List<Process> ps = ProcessBuilder.startPipeline(List.of(
                new ProcessBuilder("printf", "apple\\nbanana\\ncherry\\n"),
                new ProcessBuilder("grep", "-v", "banana"),
                new ProcessBuilder("wc", "-l")));
        Process last = ps.getLast();
        String out = new String(last.getInputStream().readAllBytes()).trim();
        for (Process p : ps) p.waitFor();
        System.out.println("⑨ startPipeline(printf | grep -v banana | wc -l) → " + out + " · 프로세스 " + ps.size() + "개");
    }
}
