package moduta;

import java.util.UUID;

/** 승인 ID. 실습에서는 UUID의 앞부분을 써요. 겹치면 기본키가 막아요. */
class Ids {
    static String approval() { return "R-" + UUID.randomUUID().toString().substring(0, 18); }
}
