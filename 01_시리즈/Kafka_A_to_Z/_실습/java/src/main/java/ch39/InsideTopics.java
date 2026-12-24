package ch39;

import static lab.Lab.*;

import java.nio.file.*;
import java.util.*;
import lab.Connect;

/** 파일을 읽는 커넥터 하나를 만들고, 무엇이 어느 토픽에 적히는지 봐요. */
public class InsideTopics {
    public static void main(String[] args) throws Exception {
        String topic = topic("stations", 1); Path file = Path.of(System.getenv("RUN"), "stations.txt"); String name = "stations";
        Files.writeString(file, "ST-101\nST-207\nST-352\n");
        Connect.put(name, "stations-file.json", "FILE", file.toAbsolutePath().toString(), "TOPIC", topic); Connect.running(name);
        await(30, "세 줄", () -> end(topic, 0) == 3);
        say("커넥터 / 일감  %s", Connect.status(name)); say("옮겨진 것      %s", all(topic).stream().map(r -> r.value()).toList());
        say("[connect-configs]"); all("connect-configs").stream().filter(r -> r.key().contains(name) || r.key().startsWith("session")).map(r -> r.key()).distinct().forEach(k -> say("  %s", k));
        say("[connect-status]"); all("connect-status").stream().map(r -> r.key()).distinct().forEach(k -> say("  %s", k));
        say("[connect-offsets] 옮긴 직후 %d줄", all("connect-offsets").size());
        await(40, "위치 저장", () -> !all("connect-offsets").isEmpty());
        var at = all("connect-offsets").getLast(); say("  %s%n  → %s", at.key().replace(file.toAbsolutePath().toString(), "…/stations.txt"), at.value());
        Connect.delete(name);
    }
}
