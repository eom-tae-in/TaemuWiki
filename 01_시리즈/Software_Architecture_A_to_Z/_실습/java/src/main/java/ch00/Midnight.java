package ch00;

import static kit.Kit.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** 같은 순간을 서버의 시간대로 읽으면 날짜가 달라져요. */
public class Midnight {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    //#region two
    /** 순간으로 견주기. 컴퓨터가 어디에 있든 같아요. */
    static String byInstant(Instant at) {
        return at.isBefore(CUT) ? "v1 200점" : "v2 300점";
    }

    /** 서버의 달력으로 견주기. 서버의 시간대에 따라 달라져요. */
    static String byServerDate(Instant at, ZoneId server) {
        var day = LocalDate.ofInstant(at, server);
        return day.isBefore(LocalDate.of(2026, 4, 1)) ? "v1 200점" : "v2 300점";
    }
    //#endregion

    public static void main(String[] args) {
        int[] w = {22, 12, 14, 14};
        row(w, "반납 확정(한국 시각)", "순간으로", "서울 서버", "UTC 서버");
        for (long ms : new long[]{-1, 0, 1}) {
            var at = CUT.plusMillis(ms);
            var seoul = at.atZone(ZoneId.of("Asia/Seoul"));
            row(w, "%tm/%<td %<tH:%<tM:%<tS.%<tL".formatted(seoul), byInstant(at), byServerDate(at, ZoneId.of("Asia/Seoul")), byServerDate(at, ZoneId.of("UTC")));
        }
        var noon = Instant.parse("2026-04-01T00:00:00Z").minusMillis(1);
        row(w, "%tm/%<td %<tH:%<tM:%<tS.%<tL".formatted(noon.atZone(ZoneId.of("Asia/Seoul"))), byInstant(noon), byServerDate(noon, ZoneId.of("Asia/Seoul")), byServerDate(noon, ZoneId.of("UTC")));
    }
}
