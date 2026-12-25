package reward;

import java.time.Instant;

/** 우리가 읽는 반납 소식. 대여의 클래스가 아니라 약속(JSON)을 보고 따로 적었어요. 모르는 칸은 지나쳐요. */
public record Returned(int schemaVersion, int epoch, String eventId, String tenant,
                         String rentalId, String rider, String bike, Instant returnedAt,
                         String station) {       // 1판에는 없던 칸. 없으면 "모름"이에요
    public Returned {
        for (var id : new String[]{eventId, tenant, rentalId, rider, bike})
            if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}")) throw new IllegalArgumentException("번호가 비었거나 이상해요");
        if (station != null && !station.matches("[A-Za-z0-9_-]{1,32}")) throw new IllegalArgumentException("대여소 번호가 이상해요");
        if (returnedAt == null) throw new IllegalArgumentException("반납 시각이 없어요");
    }
    /** 같은 지급인지 견줄 내용. */
    String fact() { return rentalId + "|" + rider + "|" + bike + "|" + returnedAt.toEpochMilli(); }
}
