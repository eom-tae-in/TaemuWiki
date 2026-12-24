package bike.map;

import java.util.Map;

/** 조각 하나의 수량. at은 원본에서 읽기 시작한 때예요. 화면은 이 시각을 함께 보여 줘요. */
public record Counts(long at, Map<String, Integer> bikes) {
    public long age() { return System.currentTimeMillis() - at; }
}
