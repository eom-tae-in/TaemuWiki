package bike.ch27;

import bike.reward.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 보내는 쪽도 같은 예시 파일로 시험해요. {@code -Dwriter=renamed}면 필드 이름이 바뀐 결함이 켜져요. */
class WritingTests {
    final JsonMapper json = JsonMapper.shared();

    // #region same
    @Test void 예시_파일과_같은_JSON을_보낸다() throws Exception {
        var e = new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN", 200);
        assertEquals(json.readTree(ReadingTests.sample()), json.readTree(write(e)));
    }
    // #endregion
    String write(RewardEvent e) {
        String sent = new RewardWriter(json).write(e);
        return "renamed".equals(System.getProperty("writer")) ? sent.replace("\"points\"", "\"point\"") : sent;
    }
}
