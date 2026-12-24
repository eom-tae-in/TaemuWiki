package gate;

import org.junit.jupiter.api.*;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 판정하는 프로그램도 테스트해요. 증거 묶음 다섯 개의 답을 먼저 정했어요. */
class ReleaseGateTests {
    static List<String> reasons(String folder) throws Exception { return ReleaseGate.decide(Path.of("evidence", folder)).reasons(); }

    // #region cases
    @Test void E01_요청_하나가_503이면_보류() throws Exception {
        assertEquals(List.of("예상과 다른 응답 1건", "5xx 5.0%가 1%를 넘음"),
                reasons("E01"));
    }
    @Test void E02_지급이_어긋나면_보류() throws Exception {
        assertEquals(List.of("지급 대사: A/R1 예정 200점, 실제 2건 400점: 중복",
                "지급 대사: A/R2 예정 200점, 실제 0건 0점: 누락"), reasons("E02"));
    }
    @Test void E03_필수_테스트가_없으면_보류() throws Exception {
        assertEquals(List.of("필수 D05: 미실행"), reasons("E03"));
    }
    @Test void E04_다시_해서_통과했으면_보류() throws Exception {
        assertEquals(1, reasons("E04").size());
        assertTrue(reasons("E04").getFirst()
                .startsWith("처음 실패의 까닭을 모름: C03"));
    }
    @Test void E05_모두_맞으면_진행() throws Exception {
        assertEquals(List.of(), reasons("E05"));
    }
    // #endregion
    @Test void 증거가_아예_없으면_통과가_아니다() throws Exception { assertEquals(4, reasons("없는_폴더").size()); }
}
