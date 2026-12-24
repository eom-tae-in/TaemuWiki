package ch31;

import static lab.Lab.*;

import org.apache.kafka.clients.producer.*;

/** 시험 데이터의 시각을 1로 적어 두면, 브로커의 첫 정리가 지나간 뒤에 남아 있을까요? */
public class OldClock {
    public static void main(String[] args) throws Exception {
        String one = topic("clock-one", 1), now = topic("clock-now", 1);     // 보관 기간은 기본값(7일)이에요
        try (var p = producer()) {
            for (int i = 0; i < 12; i++) {
                p.send(new ProducerRecord<>(one, 0, 1L, "U" + i, "손님" + i)).get();
                p.send(new ProducerRecord<>(now, 0, System.currentTimeMillis(), "U" + i, "손님" + i)).get();
            }
        }
        say("보낸 직후          시각이 1인 것 %d건, 지금인 것 %d건", all(one).size(), all(now).size());
        await(330, "첫 정리", () -> start(one, 0) > 0);                       // 브로커를 켜고 30초 뒤, 그다음은 5분마다 돌아요
        say("정리가 돈 뒤        시각이 1인 것 %d건, 지금인 것 %d건", all(one).size(), all(now).size());
    }
}
