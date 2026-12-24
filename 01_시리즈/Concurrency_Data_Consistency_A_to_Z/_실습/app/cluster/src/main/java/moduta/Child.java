package moduta;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** 다른 프로그램을 진짜 프로세스로 띄우고, 한 줄씩 말하는 것을 들어요. 멈추고(SIGSTOP) 깨울 수도 있어요. */
class Child implements AutoCloseable {
    final Process process; final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
    Child(Class<?> main, String... args) throws IOException {
        var command = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-Xmx200m", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), main.getName()));
        command.addAll(List.of(args));
        process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        Thread.startVirtualThread(() -> { try (var r = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) { for (String s; (s = r.readLine()) != null; ) lines.add(s); } catch (IOException e) { /* 끝남 */ } });
    }
    /** 이 말로 시작하는 줄을 들을 때까지 기다려요. */
    String hear(String start) throws Exception {
        for (long end = System.nanoTime() + 20_000_000_000L; System.nanoTime() < end; ) { String s = lines.poll(200, TimeUnit.MILLISECONDS); if (s != null && s.startsWith(start)) return s; }
        throw new IllegalStateException("듣지 못했어요: " + start);
    }
    int heard(String line) { return (int) lines.stream().filter(line::equals).count(); }
    void freeze() throws Exception { signal("-STOP"); }
    void thaw() throws Exception { signal("-CONT"); }
    private void signal(String s) throws Exception { new ProcessBuilder("kill", s, "" + process.pid()).start().waitFor(); }
    @Override public void close() throws Exception { thaw(); process.destroyForcibly().waitFor(); }
}
