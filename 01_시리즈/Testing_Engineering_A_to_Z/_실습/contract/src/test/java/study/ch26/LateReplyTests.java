package study.ch26;

import org.junit.jupiter.api.Test;
import study.http.UnlockBook;
import study.http.UnlockBook.State;

import static org.junit.jupiter.api.Assertions.*;

/** 늦은 답이 어디에 적히는지 봐요. {@code -Dbook=bike}면 자전거 번호로 찾는 결함이 켜져요. */
class LateReplyTests {
    static final boolean BY_BIKE = "bike".equals(System.getProperty("book"));

    // #region late
    @Test void 늦은_답은_그_명령에만_적힌다() {
        var book = new UnlockBook();
        book.sent("D1", "R1", "B17", 0);                // R1의 명령. 답이 없어요
        book.sent("D2", "R2", "B17", 600);              // 반납하고 다른 사람이 빌렸어요

        late(book, "D1", "B17");                        // 이제야 D1의 답이 와요

        assertAll(() -> assertEquals(State.OPENED, book.state("D1"), "R1의 명령"),
                () -> assertEquals(State.PENDING, book.state("D2"), "R2의 명령"));
    }
    // #endregion

    // #region human
    @Test void 기한이_지나면_사람에게_넘긴다() {
        var book = new UnlockBook();
        book.sent("D1", "R1", "B17", 0);

        book.handOver(299, 300);
        assertEquals(State.PENDING, book.state("D1"));
        book.handOver(300, 300);
        assertEquals(State.NEEDS_HUMAN, book.state("D1"));

        late(book, "D1", "B17");                        // 넘긴 뒤에 온 답도 사실이에요
        assertEquals(State.OPENED, book.state("D1"));
    }
    // #endregion

    static void late(UnlockBook book, String command, String bike) {
        if (!BY_BIKE) { book.opened(command); return; }
        String newest = command;
        for (var l : book.lines()) if (l.bike.equals(bike)) newest = l.command;     // 결함: 그 자전거의 최신 줄
        book.opened(newest);
    }
}
