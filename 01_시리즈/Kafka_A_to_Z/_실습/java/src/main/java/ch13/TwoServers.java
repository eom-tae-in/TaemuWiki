package ch13;

import static lab.Lab.*;

import java.util.concurrent.*;

/** 같은 키라도 서버 두 대가 보내면, 일어난 순서가 아니라 도착한 순서로 적혀요. */
public class TwoServers {
    public static void main(String[] args) throws Exception {
        String topic = topic("two-servers", 3);
        try (var one = producer(); var two = producer()) {
            // #region race
            var slow = CompletableFuture.runAsync(() -> { pause(200); quietly(() -> send(one, topic, null, "A:B17", "8 대여 중")); });   // 서버 1: 잠깐 멈칫
            send(two, topic, null, "A:B17", "9 반납됨");                                                   // 서버 2: 바로 보냄
            // #endregion
            slow.get();
        }
        say("일어난 순서: 8 대여 중 → 9 반납됨");
        for (var r : all(topic)) say("파티션 %d, 오프셋 %d: %s", r.partition(), r.offset(), r.value());
        // #region newest
        int newest = 0;
        for (var r : all(topic)) {
            int version = Integer.parseInt(r.value().split(" ")[0]);
            if (version <= newest) {
                say("버전 %d은 이미 본 %d보다 옛것이라 버려요", version, newest);
                continue;
            }
            newest = version;
        }
        // #endregion
        say("지도에 남은 상태: %d", newest);
    }
    static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }
    static void quietly(Callable<?> c) { try { c.call(); } catch (Exception e) { throw new RuntimeException(e); } }
}
