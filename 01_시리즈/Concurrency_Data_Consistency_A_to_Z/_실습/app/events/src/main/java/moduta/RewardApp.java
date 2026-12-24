package moduta;

import java.time.Duration;
import java.util.List;
import org.apache.kafka.clients.consumer.*;

/** 보상 소비자 프로세스. 정한 자리에서 진짜로 꺼져요. 29장에서 다른 프로세스로 띄워요. */
class RewardApp {
    /** args: DB, 토픽, 꺼질 자리, 위치를 먼저 적나(first|after) */
    public static void main(String[] args) {
        var rewards = new Rewards(new Db(args[0])); String topic = args[1], stopAt = args[2]; boolean first = args[3].equals("first");
        if (stopAt.equals("수신 기록 뒤")) rewards.afterReceipt = () -> halt(stopAt);
        try (var consumer = Topic.consumer("rewards-" + topic, "session.timeout.ms", 6000)) {
            consumer.subscribe(List.of(topic)); long quiet = System.nanoTime() + 12_000_000_000L; System.out.println("준비");
            if (first) {
                while (System.nanoTime() < quiet) {
                    var records = consumer.poll(Duration.ofMillis(300)); if (records.isEmpty()) continue;
                    // #region first
                    consumer.commitSync();                       // 위치부터 앞으로
                    if (stopAt.equals("위치만 적은 뒤")) halt(stopAt);   // 기록
                    for (var r : records) rewards.accept(Reward.of(r.value()));
                    // #endregion
                    System.out.println("처리함");
                }
            } else {
                while (System.nanoTime() < quiet) {
                    // #region loop
                    var records = consumer.poll(Duration.ofMillis(300));
                    for (var r : records) {
                        var result = rewards.accept(Reward.of(r.value()));   // DB 커밋
                        if (stopAt.equals("DB 커밋 뒤")) halt(stopAt);   // 기록
                        System.out.println("판정 " + result);
                    }
                    consumer.commitSync();                       // 그다음에 위치
                    // #endregion
                }
            }
        }
        System.exit(0);
    }
    static void halt(String here) { System.out.println("꺼짐 " + here); System.out.flush(); Runtime.getRuntime().halt(1); }
}
