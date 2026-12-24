package study.ch13;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import study.ch12.UnlockerUnderTest;
import study.unlock.*;

import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VerifyTests {
    // #region setup
    @Mock Device device;

    void 응답을_잃고_기록은_찾아진다() throws Exception {
        doThrow(new TimeoutException("응답 없음")).when(device).send("D1");
        when(device.lookup("D1")).thenReturn(Result.OPENED);
    }
    // #endregion

    // #region answer
    @Test void 답만_본다() throws Exception {
        응답을_잃고_기록은_찾아진다();

        assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
    }
    // #endregion

    // #region verify
    @Test void 한_번_보내고_같은_번호로_묻는다() throws Exception {
        응답을_잃고_기록은_찾아진다();

        assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));

        verify(device).send("D1");                    // 정확히 한 번
        verify(device).lookup("D1");                  // 같은 번호로
    }
    // #endregion
}
