package bike.ch27;

import bike.reward.*;
import bike.reward.RewardReader.BadEvent;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** 보낸 쪽과 함께 쓰는 예시 파일로 읽기를 시험해요. DB도 스프링도 없어요. */
class ReadingTests {
    final JsonMapper json = JsonMapper.shared();
    final RewardReader reader = new RewardReader(json);
    static String sample() throws Exception {
        try (var in = ReadingTests.class.getResourceAsStream("/events/ride-returned.v1.json")) { return new String(in.readAllBytes(), StandardCharsets.UTF_8); }
    }

    // #region sample
    @Test void 예시_파일을_읽는다() throws Exception {
        assertEquals(new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN", 200), reader.read(sample()));
    }
    // #endregion

    // #region changed
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            점수가 없음       | "points": 200 | "point": 200    | points: 정수가 아님
            점수가 글자       | "points": 200 | "points": "200" | points: 정수가 아님
            점수가 소수       | "points": 200 | "points": 200.5 | points: 정수가 아님
            받을 사람이 없음  | "rider": "U1" | "rider": null   | rider: 없음
            단위가 바뀜       | "points": 200 | "points": 2000  | points: 범위 밖 2000
            모르는 버전       | "schema": 1   | "schema": 2     | 모르는 버전 2
            """)
    void 계약을_어기면_거절한다(String why, String from, String to, String reason)
            throws Exception {
        String changed = sample().replace(from, to);
        assertNotEquals(sample(), changed);             // 정말 바뀌었는지 먼저 봐요
        var bad = assertThrows(BadEvent.class, () -> reader.read(changed));
        assertEquals(reason, bad.getMessage());
    }
    // #endregion

    // #region more
    @Test void 모르는_필드는_무시한다() throws Exception {
        String more = sample().replace("\"schema\": 1,", "\"schema\": 1, \"weather\": \"맑음\",");
        assertEquals(reader.read(sample()), reader.read(more));
    }
    // #endregion
}
