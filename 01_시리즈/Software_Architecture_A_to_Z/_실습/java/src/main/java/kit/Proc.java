package kit;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.List;

/** 자바 프로그램을 따로 띄워요. 첫 줄에 "PORT 번호"를 말하면 준비된 거예요. */
public final class Proc implements AutoCloseable {
    public final Process process; public final int port; final BufferedReader out;

    public Proc(Class<?> main, Object... args) {
        try {
            process = builder(main, args).start(); out = process.inputReader(java.nio.charset.StandardCharsets.UTF_8);
            String first = out.readLine(); if (first == null || !first.startsWith("PORT ")) throw new IllegalStateException("켜지지 않았어요: " + first);
            port = Integer.parseInt(first.substring(5));
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    static ProcessBuilder builder(Class<?> main, Object... args) {
        var cmd = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dsun.net.httpserver.nodelay=true", "-cp", System.getProperty("java.class.path"), main.getName()));
        for (var a : args) cmd.add(String.valueOf(a));
        return new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD);
    }
    /** 끝까지 돌리고 말한 것을 모두 돌려줘요. */
    public static List<String> lines(Class<?> main, Object... args) throws Exception {
        var p = builder(main, args).start(); try (var r = p.inputReader(java.nio.charset.StandardCharsets.UTF_8)) { var all = r.lines().toList(); p.waitFor(); return all; }
    }
    /** 인사할 틈을 주지 않고 끝내요. */
    public void kill() { process.destroyForcibly(); try { process.waitFor(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    @Override public void close() { kill(); }
}
