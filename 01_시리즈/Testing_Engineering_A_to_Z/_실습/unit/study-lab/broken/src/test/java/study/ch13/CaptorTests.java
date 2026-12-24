package study.ch13;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import study.unlock.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CaptorTests {
    record Notice(String to, String text) {}
    interface Mail { void send(Notice notice); }

    static void tellReturned(Mail mail, String rider, long won) {
        mail.send(new Notice(rider, "반납 완료, 초과 요금 " + won + "원 (" + System.nanoTime() + ")"));
    }

    // #region captor
    @Test void 만들어_넘긴_객체를_꺼내_본다() {
        Mail mail = mock(Mail.class);
        tellReturned(mail, "U1", 200);

        ArgumentCaptor<Notice> sent = ArgumentCaptor.forClass(Notice.class);
        verify(mail).send(sent.capture());                          // 넘긴 것을 붙잡아요

        assertEquals("U1", sent.getValue().to());
        assertTrue(sent.getValue().text().contains("200원"), sent.getValue().text());
    }
    // #endregion

    // #region effect
    @Test void 한_번_불렀다고_한_번_열린_것은_아니다() throws Exception {
        Device lock = mock(Device.class);                           // 아무 일도 하지 않는 대역
        new Unlocker(lock).open("D1");
        verify(lock).send("D1");                                    // 통과. 열린 문은 하나도 없어요
    }
    // #endregion
}
