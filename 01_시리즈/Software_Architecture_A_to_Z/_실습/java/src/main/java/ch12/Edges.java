package ch12;

import static kit.Kit.*;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/** 바깥에서 온 글자를 식별자, 점수, 시각으로 바꾸는 문. 여기를 지난 값은 안에서 다시 검사하지 않아요. */
public class Edges {
    //#region id
    record RentalNo(String value) {
        RentalNo {
            if (value == null || !value.matches("[A-Za-z0-9_-]{1,32}"))
                throw new IllegalArgumentException("번호는 영문, 숫자, _-로 1~32자");
        }
    }

    /** 시각은 밀리초까지만 받아요. 더 잘게 온 것은 자르지 않고 돌려보내요. */
    record ReturnedAt(Instant value) {
        ReturnedAt {
            if (!value.equals(value.truncatedTo(ChronoUnit.MILLIS)))
                throw new IllegalArgumentException("시각은 밀리초까지");
        }
        static ReturnedAt parse(String s) {
            return new ReturnedAt(OffsetDateTime.parse(s).toInstant());
        }
    }
    //#endregion

    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    static String policy(ReturnedAt at) { return at.value().isBefore(CUT) ? "v1 200점" : "v2 300점"; }

    public static void main(String[] args) {
        int[] w = {42};
        say("[번호]");
        for (var s : new String[]{"R1", "", " R1", "R1;DROP", "a".repeat(32), "a".repeat(33)})
            row(w, s.length() > 20 ? "a를 " + s.length() + "번" : "\"" + s + "\"", attempt(() -> { new RentalNo(s); return "받음"; }).replace("실패: IllegalArgumentException", "거절"));
        say("[시각]");
        for (var s : new String[]{"2026-03-31T23:59:59.999+09:00", "2026-04-01T00:00:00+09:00", "2026-03-31T15:00:00Z", "2026-03-31T23:59:59.999999+09:00", "2026-04-01T00:00:00"})
            row(w, s, attempt(() -> policy(ReturnedAt.parse(s))).replaceAll("실패: DateTimeParseException.*", "거절: 시간대가 없어요").replace("실패: IllegalArgumentException", "거절"));
        say("[자르거나 올림하면]");
        var fine = OffsetDateTime.parse("2026-03-31T23:59:59.999999+09:00").toInstant();
        var up = Instant.ofEpochMilli(Math.round(fine.toEpochMilli() + 0.999));
        row(w, "…59.999999를 밀리초로 자르면", policy(new ReturnedAt(fine.truncatedTo(ChronoUnit.MILLIS))));
        row(w, "…59.999999를 밀리초로 올림하면", policy(new ReturnedAt(up)));
    }
}
