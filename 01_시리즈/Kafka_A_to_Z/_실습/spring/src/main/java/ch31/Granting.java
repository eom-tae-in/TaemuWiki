package ch31;

import java.util.*;
import lab.Ledger;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 시험할 코드. 버그 다섯 개를 하나씩 켤 수 있어요(-Dbug=이름). */
public final class Granting {
    private Granting() {}
    static boolean bug(String name) { return name.equals(System.getProperty("bug")); }

    // #region rule
    /** 1. 계산 규칙: 세 시간까지 반납하면 200점 */
    static int points(long minutes) {
        return bug("계산") ? (minutes < 180 ? 200 : 0) : (minutes <= 180 ? 200 : 0);
    }
    // #endregion

    // #region serde
    /** 2. 보내는 쪽과 읽는 쪽의 변환기 */
    static Class<?> writes() {
        return bug("변환기") ? LongSerializer.class : IntegerSerializer.class;
    }
    static Class<?> reads() { return IntegerDeserializer.class; }

    static ProducerRecord<String, Number> grant(String ride, long minutes) {
        int points = points(minutes);
        return new ProducerRecord<>("granted", ride,
                bug("변환기") ? (Number) (long) points : (Number) points);
    }
    // #endregion

    // #region topics
    /** 3과 4. 배포할 때 만드는 토픽 */
    static List<NewTopic> topics() {
        var out = new ArrayList<>(List.of(
                new NewTopic("returns", 3, (short) 1),
                new NewTopic("riders", bug("파티션 수") ? 2 : 3, (short) 1),
                new NewTopic("named", 3, (short) 1)));
        if (!bug("빠진 토픽")) out.add(new NewTopic("granted", 1, (short) 1));
        return out;
    }
    // #endregion

    // #region join
    /** 반납에 손님 이름을 붙이는 스트림 */
    static Topology join() {
        var b = new StreamsBuilder();
        KTable<String, String> riders = b.table("riders");
        b.<String, String>stream("returns")
                .join(riders, (ride, name) -> ride + " " + name)
                .to("named");
        return b.build();
    }
    // #endregion

    // #region order
    /** 5. 지급과 위치 저장의 순서 */
    static void handle(KafkaConsumer<String, String> c, String ride, Ledger ledger)
            throws Exception {
        if (bug("저장 먼저")) {
            c.commitSync();
            stopHere();
            ledger.pay(ride, "app");
        } else {
            ledger.pay(ride, "app");
            stopHere();
            c.commitSync();
        }
    }
    // #endregion
    /** 프로세스를 죽여 보는 시험에서만 여기서 끝나요. */
    static void stopHere() { if (Boolean.getBoolean("halt")) Runtime.getRuntime().halt(137); }
}
