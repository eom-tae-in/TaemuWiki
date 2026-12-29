package pebble.stats;

import java.util.List;

/** 대여소별 줄과 지역 합계예요. 이용자 수는 더할 수 없어서 합계를 따로 구해요. */
public record Report(List<StationDay> stations, StationDay total) {}
