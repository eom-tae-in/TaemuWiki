package lab;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.Objects;

/** 켜진 Kafka Connect 일꾼에게 REST로 말해요. */
public final class Connect {
    private Connect() {}
    public static final String URL = Objects.requireNonNullElse(System.getenv("CONNECT"), "");
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static String call(String method, String path, String json) throws Exception {
        if (!URL.startsWith("http://127.0.0.1:")) throw new IllegalStateException("켜진 Connect가 없어요. ./connect/start.sh 를 먼저 실행해요");
        var body = json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json);
        var r = HTTP.send(HttpRequest.newBuilder(URI.create(URL + path)).header("Content-Type", "application/json").method(method, body).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() >= 400) throw new IllegalStateException(r.statusCode() + " " + r.body());
        return r.body();
    }
    /** connect/ 폴더의 설정에서 SCHEMA와 PG_PORT를 바꿔 커넥터를 만들고, 일을 시작할 때까지 기다려요. */
    public static void create(String name, String file, Pg pg, String... replace) throws Exception {
        String json = Files.readString(Path.of("connect", file)).replace("SCHEMA", pg.schema).replace("PG_PORT", System.getenv("PG_PORT"));
        for (int i = 0; i < replace.length; i += 2) json = json.replace(replace[i], replace[i + 1]);
        call("PUT", "/connectors/" + name + "/config", json);
        running(name);
    }
    /** connect/ 폴더의 설정에서 적힌 글자만 바꿔 커넥터를 만들어요. 기다리지는 않아요. */
    public static void put(String name, String file, String... replace) throws Exception {
        String json = Files.readString(Path.of("connect", file));
        for (int i = 0; i < replace.length; i += 2) json = json.replace(replace[i], replace[i + 1]);
        call("PUT", "/connectors/" + name + "/config", json);
    }
    /** "커넥터의 상태 / 일감마다의 상태" */
    public static String status(String name) throws Exception {
        var all = java.util.regex.Pattern.compile("\"state\":\"([A-Z]+)\"").matcher(call("GET", "/connectors/" + name + "/status", null)).results().map(m -> m.group(1)).toList();
        return all.get(0) + " / " + all.subList(1, all.size());
    }
    public static void running(String name) throws Exception {
        Lab.await(60, "커넥터 " + name, () -> {
            try { String s = call("GET", "/connectors/" + name + "/status", null); if (s.contains("FAILED")) throw new AssertionError(s); return s.split("RUNNING", -1).length > 2; }
            catch (IllegalStateException | java.io.IOException notYet) { return false; }
        });
    }
    public static void delete(String name) throws Exception { call("DELETE", "/connectors/" + name, null); }

    /** 일꾼을 인사 없이 죽여요. */
    public static void kill() throws Exception { kill("connect", "CONNECT_PID"); }
    public static void killSecond() throws Exception { kill("connect2", "CONNECT2_PID"); }
    private static void kill(String file, String pid) throws Exception {
        String state = Files.readString(Path.of(".runtime", Objects.requireNonNullElse(System.getenv("KF_NAME"), "single") + "-" + file + ".env"));
        new ProcessBuilder("kill", "-KILL", state.replaceAll("(?s).*" + pid + "=(\\d+).*", "$1")).start().waitFor();
    }
    /** 같은 설정으로 다시 켜요. */
    public static void boot() throws Exception {
        if (new ProcessBuilder("./connect/start.sh", "boot").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() != 0) throw new IllegalStateException("Connect를 다시 켜지 못했어요");
    }
}
