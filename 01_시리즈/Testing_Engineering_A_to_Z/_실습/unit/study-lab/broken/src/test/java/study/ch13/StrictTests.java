package study.ch13;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import study.ch12.UnlockerUnderTest;
import study.unlock.*;

import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 응답을 잃은 뒤 엉뚱한 번호(R1)로 묻는 구현을 세 가지로 준비한 대역에 돌려요. -Dunlock=wrongid */
class StrictTests {
    // #region loose
    @Test void 아무_번호나_받는_스텁() throws Exception {
        Device device = mock(Device.class);
        doThrow(new TimeoutException()).when(device).send(any());
        when(device.lookup(any())).thenReturn(Result.OPENED);          // any()가 틀린 번호를 덮어요

        assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
    }
    @Test void 번호를_정한_느슨한_스텁() throws Exception {
        Device device = mock(Device.class);
        doThrow(new TimeoutException()).when(device).send("D1");
        when(device.lookup("D1")).thenReturn(Result.OPENED);           // R1에는 null을 돌려줘요

        assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
    }
    // #endregion

    // #region strict
    @Nested @ExtendWith(MockitoExtension.class) class 엄격한_스텁 {
        @Mock Device device;

        @Test void 번호가_다르면_바로_멈춘다() throws Exception {
            doThrow(new TimeoutException()).when(device).send("D1");
            when(device.lookup("D1")).thenReturn(Result.OPENED);

            assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
        }
        @Test void 쓰지_않은_준비도_알려준다() {
            when(device.lookup("D1")).thenReturn(Result.OPENED);       // send가 성공해서 묻지 않아요

            assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
        }
    }
    // #endregion
}
