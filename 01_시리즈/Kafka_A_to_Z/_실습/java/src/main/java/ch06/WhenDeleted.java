package ch06;

import static lab.Lab.*;

/** 보존을 3초로 두고 0.5초마다 한 건씩 8초 동안 적어요. 세그먼트를 언제 바꾸는지만 달라요. */
public class WhenDeleted {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { watch("세그먼트를 " + args[0] + "ms마다 바꿈", "retention.ms=3000", "segment.ms=" + args[0]); return; }   // 기록
        watch("세그먼트를 안 바꿈(기본 7일)", "retention.ms=3000");
        watch("세그먼트를 1초마다 바꿈", "retention.ms=3000", "segment.ms=1000");
    }

    static void watch(String name, String... settings) throws Exception {
        String topic = topic("when-deleted", 1, settings);
        say("[%s]", name);
        try (var p = producer()) {
            for (int i = 0; i <= 16; i++) {
                send(p, topic, 0, "k", "반납 " + i);
                if (i > 0 && i % 4 == 0) {
                    long first = start(topic, 0);
                    say("%d초  남은 번호 %d에서 %d까지, 가장 오래된 것은 %.1f초 전", i / 2, first, i, (i - first) * 0.5);
                }
                Thread.sleep(500);
            }
        }
        await(15, "모두 삭제", () -> start(topic, 0) == 17);
        say("쓰기를 멈추고 기다리면  남은 줄 0, 다음 번호 %d", end(topic, 0));
    }
}
