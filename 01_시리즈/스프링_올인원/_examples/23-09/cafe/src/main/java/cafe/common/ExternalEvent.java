package cafe.common;

import java.util.UUID;

/** 카페 밖으로도 알릴 사건. 발행하면 주문과 같은 트랜잭션으로 편지함(outbox)에 적혀요. */
public interface ExternalEvent {
    UUID eventId();

    String topic();

    /** 같은 키는 보낸 순서대로 도착해요. */
    String key();
}
