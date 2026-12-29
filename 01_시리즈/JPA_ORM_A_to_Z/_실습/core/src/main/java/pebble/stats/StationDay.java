package pebble.stats;

/** 대여소 한 곳의 실적이에요. 실적이 없어도 줄은 남고, 숫자가 0이에요. */
public record StationDay(String stationId, String name, long rentals, long riders, long billedKrw, long paidKrw) {
    public long unpaidKrw() { return billedKrw - paidKrw; }
}
