package ch39;

import static lab.Lab.*;

import java.nio.file.*;
import lab.Connect;

/** 일꾼 둘 가운데 일감을 맡은 쪽을 죽여요. 남은 일꾼이 언제 이어받나요? */
public class WorkerGone {
    public static void main(String[] args) throws Exception {
        String topic = topic("stations", 1), name = "stations"; Path file = Path.of(System.getenv("RUN"), "moving.txt").toAbsolutePath(); Files.writeString(file, "ST-101\n"); Files.writeString(Path.of(file + ".other"), "");
        Connect.put(name, "stations-file.json", "FILE", file.toString(), "TOPIC", topic); Connect.running(name); await(30, "첫 줄", () -> end(topic, 0) == 1);
        String second = System.getenv("CONNECT2").substring(7);
        // 일감이 두 번째 일꾼에게 없으면 첫 번째가 맡은 거예요. 물어볼 일꾼은 살아 있어야 하니 두 번째에 있을 때만 시작해요
        for (int i = 0; i < 10 && !worker(name).equals(second); i++) {        // 다른 커넥터로 첫 일꾼을 채우고 다시 만들어요
            Connect.delete(name); Connect.put("other" + i, "stations-file.json", "FILE", file + ".other", "TOPIC", topic + "-other"); Connect.running("other" + i);
            Connect.put(name, "stations-file.json", "FILE", file.toString(), "TOPIC", topic); Connect.running(name);
        }
        check(worker(name).equals(second), "일감이 두 번째 일꾼에 없어요");
        long before = end(topic, 0), died = System.nanoTime(); Connect.killSecond(); Files.writeString(file, "ST-207\n", StandardOpenOption.APPEND);
        String last = ""; while (true) {
            String now = Connect.status(name) + ", 맡은 일꾼 " + (worker(name).equals(second) ? "둘째(죽음)" : "첫째"); if (!now.equals(last)) { say("%5.1f초  커넥터 / 일감 %s", (System.nanoTime() - died) / 1e9, now); last = now; }
            if (all(topic).stream().skip(before).anyMatch(r -> r.value().equals("ST-207"))) break; Thread.sleep(100);
            if (System.nanoTime() - died > 90e9) throw new IllegalStateException("이어받지 않았어요");
        }
        say("%5.1f초  죽은 뒤에 적은 줄이 토픽에 도착", (System.nanoTime() - died) / 1e9);
    }
    /** 일감을 맡았다고 적힌 일꾼의 주소 */
    static String worker(String name) throws Exception { return Connect.call("GET", "/connectors/" + name + "/status", null).replaceAll("(?s).*\"tasks\":\\[.*?\"worker_id\":\"([^\"]+)\".*", "$1"); }
}
