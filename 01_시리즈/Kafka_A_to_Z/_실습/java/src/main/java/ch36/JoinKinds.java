package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import java.util.function.Function;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.errors.TopologyException;
import org.apache.kafka.streams.kstream.*;

/** 반납에 손님 이름을 붙여요. 두 토픽의 파티션 수와 나누는 방법이 다르면 짝을 못 만나요. */
public class JoinKinds {
    static String returns, riders;

    // #region joins
    static KStream<String, String> withTable(StreamsBuilder b) {
        KTable<String, String> names = b.table(riders);   // 파티션을 나눠 맡아요
        return b.<String, String>stream(returns)
                .join(names, (ride, name) -> ride + " " + name);
    }
    static KStream<String, String> withGlobal(StreamsBuilder b) {
        GlobalKTable<String, String> names = b.globalTable(riders); // 통째로 가져요
        return b.<String, String>stream(returns)
                .join(names, (rider, ride) -> rider,
                        (ride, name) -> ride + " " + name);
    }
    static KStream<String, String> movedThenTable(StreamsBuilder b) {
        KTable<String, String> names = b.table(riders);
        return b.<String, String>stream(returns)
                .repartition(Repartitioned.numberOfPartitions(6)) // 손님 토픽에 맞춰요
                .join(names, (ride, name) -> ride + " " + name);
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "off");    // 일부러 낸 오류의 긴 로그는 끄고 이름만 적어요
        say("%s%s", wide("반납 3칸, 손님은", 34), "이름이 붙은 반납");
        make(6, false); one("6칸, KTable", JoinKinds::withTable); one("6칸, 반납을 6칸으로 다시 나눔", JoinKinds::movedThenTable); one("6칸, GlobalKTable", JoinKinds::withGlobal);
        make(3, false); one("3칸, KTable", JoinKinds::withTable);
        make(3, true); one("3칸이지만 다른 방법으로 나눔", JoinKinds::withTable);
        say("");
        // 다시 나누는 토픽이 하나라도 있으면 파티션 수를 검사해요
        make(6, false);
        // #region checked
        Function<StreamsBuilder, KStream<String, String>> alsoCounts = b -> {
            var named = withTable(b);
            // 손님별로 세는 줄을 더했을 뿐이에요
            named.groupBy((rider, line) -> rider.substring(0, 1)).count();
            return named;
        };
        // #endregion
        one("6칸, KTable, 세는 줄을 더함", alsoCounts);
    }

    /** 반납 12건과 손님 12명. other면 손님 토픽을 다른 규칙(번호순)으로 나눠 담아요. */
    static void make(int riderPartitions, boolean other) throws Exception {
        returns = topic("returns", 3); riders = topic("riders", riderPartitions);
        try (var p = producer()) {
            for (int i = 1; i <= 12; i++) send(p, riders, other ? (Integer) (i % riderPartitions) : null, "U" + i, "손님" + i);
            for (int i = 1; i <= 12; i++) send(p, returns, null, "U" + i, "R" + i);
        }
    }

    static void one(String what, Function<StreamsBuilder, KStream<String, String>> join) throws Exception {
        var b = new StreamsBuilder(); var named = Collections.synchronizedList(new ArrayList<String>());
        join.apply(b).foreach((rider, line) -> named.add(line));
        String app = group("join");
        // 손님 토픽을 다 읽은 뒤에 반납을 보게 해요(먼저 온 반납은 짝이 없으니까요)
        var s = new KafkaStreams(b.build(), settings(app, "max.task.idle.ms", 2000)); Throwable[] broke = {null};
        s.setUncaughtExceptionHandler(e -> { broke[0] = e; return org.apache.kafka.streams.errors.StreamsUncaughtExceptionHandler.StreamThreadExceptionResponse.SHUTDOWN_CLIENT; });
        try (s) {
            s.start(); await(60, what, () -> broke[0] != null || s.state() == KafkaStreams.State.RUNNING && (what.contains("Global") ? caught(app, returns) : caught(app, returns, riders)));
            if (broke[0] == null) say("%s%d건 / 12건", wide(what, 34), named.size());
            else { Throwable e = broke[0]; while (e.getCause() != null && !(e instanceof TopologyException)) e = e.getCause(); say("%s안 켜짐: %s%n  %s", wide(what, 34), e.getClass().getSimpleName(), e.getMessage().replaceAll("stream-thread \\[.*?\\] ", "").replaceAll("lab06-[a-z]+-[0-9a-f-]+", "…")); }
        }
    }
}
