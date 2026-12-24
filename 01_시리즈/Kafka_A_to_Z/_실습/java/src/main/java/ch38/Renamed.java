package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.function.Consumer;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 거르는 한 줄을 더해서 배포했더니 합계가 처음부터 시작해요. */
public class Renamed {
    // #region auto
    static void before(KStream<String, String> returns) {
        returns.groupByKey().count();
    }
    static void after(KStream<String, String> returns) {
        returns.filter((rider, event) -> !event.isEmpty())   // 한 줄 더했어요
               .groupByKey().count();
    }
    // #endregion
    // #region named
    static void namedBefore(KStream<String, String> returns) {
        returns.groupByKey().count(Materialized.as("by-rider"));
    }
    static void namedAfter(KStream<String, String> returns) {
        returns.filter((rider, event) -> !event.isEmpty())
               .groupByKey().count(Materialized.as("by-rider"));
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "off");
        two("이름을 안 붙임", Renamed::before, Renamed::after); two("이름을 붙임", Renamed::namedBefore, Renamed::namedAfter);
        say("[이름을 꼭 붙이게 하는 설정]");
        // #region strict
        var strict = settings(group("strict"),
                "ensure.explicit.internal.resource.naming", true);
        // 설정을 켤 때만 넘기면 검사하지 않아요. 만들 때부터 넘겨요
        for (var b : new StreamsBuilder[] {new StreamsBuilder(),
                new StreamsBuilder(new TopologyConfig(new StreamsConfig(strict)))}) {
            before(b.stream("returns"));
            try { new KafkaStreams(b.build(strict), strict).close(); say("  통과해요"); }
            catch (Exception e) { say("  막아요: %s", why(e)); }
        }
        // #endregion
    }
    static String why(Exception e) { return e.getMessage().split("\n")[0].replace(": Following", ":\n    Following").replace("named: ", "named:\n    "); }
    static void two(String what, Consumer<KStream<String, String>> v1, Consumer<KStream<String, String>> v2) throws Exception {
        String topic = topic("returns", 1), app = group("named"); say("[%s]", what);
        try (var p = producer()) { for (int i = 1; i <= 5; i++) send(p, topic, 0, "U1", "E" + i); step("1판, 반납 5건", app, topic, v1, 5); send(p, topic, 0, "U1", "E6"); step("2판, 반납 1건 더", app, topic, v2, 6); }
        say("  브로커에 남은 토픽"); made(app).forEach(t -> say("    %s", t));
    }
    static void step(String what, String app, String topic, Consumer<KStream<String, String>> v, long end) throws Exception {
        var b = new StreamsBuilder(); v.accept(b.stream(topic)); var t = b.build(); String name = t.describe().globalStores().isEmpty() ? storeName(t) : "";
        try (var s = run(t, app)) { await(20, "끝까지", () -> saved(app, topic, 0) != null && saved(app, topic, 0) == end); say("  %s U1의 횟수 %s   (저장소 %s)", wide(what, 18), store(s, name).get("U1"), name); }
    }
    static String storeName(Topology t) { var m = java.util.regex.Pattern.compile("stores: \\[([^\\]]+)\\]").matcher(t.describe().toString()); return m.find() ? m.group(1) : ""; }
}
