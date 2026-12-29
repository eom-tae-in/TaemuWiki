package pebble.part6;

import java.util.List;

import pebble.lab.SqlTrace;

/** SELECT를 "무엇을 읽으러 갔나"로 나눠 세요. from 바로 뒤에 오는 표가 기준이에요. */
record Tally(long list, long station, long attempts, long total, long rows) {

    static Tally now() {
        List<SqlTrace.Event> selects = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).toList();
        return new Tally(from(selects, "rental"), from(selects, "station"), from(selects, "payment_attempt"),
                selects.size(), selects.stream().mapToLong(e -> e.rows == null ? 0 : e.rows).sum());
    }

    private static long from(List<SqlTrace.Event> selects, String table) {
        return selects.stream().filter(e -> e.sql.matches("(?is)^.*?\\sfrom\\s+" + table + "\\s.*")
                && !e.sql.substring(0, e.sql.toLowerCase().indexOf(" from " + table)).toLowerCase().contains(" from ")).count();
    }

    @Override public String toString() {
        return "목록 %d + 대여소 %d + 결제 %d = %d번, 읽은 행 %d".formatted(list, station, attempts, total, rows);
    }
}
