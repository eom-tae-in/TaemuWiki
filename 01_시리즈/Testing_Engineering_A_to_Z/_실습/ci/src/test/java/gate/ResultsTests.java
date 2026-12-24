package gate;

import gate.Results.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResultsTests {
    @TempDir Path folder;
    Outcome of(String inside) throws Exception {
        Files.writeString(folder.resolve("TEST-x.xml"), "<testsuite timestamp=\"2026-03-10T10:00:00Z\"><testcase name=\"D05_대사()\">" + inside + "</testcase></testsuite>");
        return Results.required(List.of("D05"), Results.read(List.of(folder), null)).get("D05").outcome();
    }
    static String failure(String type) { return "<failure type=\"" + type + "\"/>"; }
    // #region outcomes
    @Test void 실패를_나눈다() throws Exception {
        assertEquals(Outcome.통과, of(""));
        assertEquals(Outcome.건너뜀, of("<skipped/>"));
        assertEquals(Outcome.회귀_실패, of(failure("org.opentest4j.AssertionFailedError")));
        assertEquals(Outcome.회귀_실패, of(failure("java.lang.NullPointerException")));
        assertEquals(Outcome.환경_오류, of(failure("java.net.ConnectException")));
    }
    @Test void 다른_테스트가_돌았으면_미실행이다() throws Exception {
        of("");
        assertEquals(Outcome.미실행, Results.required(List.of("C03"), Results.read(List.of(folder), null)).get("C03").outcome());
    }
    @Test void 이번_실행보다_먼저면_오래된_결과다() throws Exception {
        of("");
        var cases = Results.read(List.of(folder), Instant.parse("2026-03-10T10:00:01Z"));
        assertEquals(Outcome.오래된_결과, cases.getFirst().outcome());
    }
    // #endregion
}
