package study.ch09;

import org.junit.jupiter.api.*;

import java.util.concurrent.CountDownLatch;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 값을 바꾸고 되돌려 놓으니 순서는 상관없어요. 그런데 같은 순간에 돌면 깨져요. */
class PriceSwitchTests {
    static int price = 200;                                     // 프로그램 전체가 함께 쓰는 설정
    static final CountDownLatch raised = new CountDownLatch(1); // 둘이 겹치는 순간을 만들어요
    static final CountDownLatch asked = new CountDownLatch(1);

    // #region parallel
    @Test void 심야에는_한_구간이_300원이다() throws Exception {
        price = 300;
        try {
            raised.countDown();
            asked.await(1, SECONDS);
            assertEquals(300, price);
        } finally {
            price = 200;                                        // 되돌려 놓아요
        }
    }

    @Test void 낮에는_한_구간이_200원이다() throws Exception {
        raised.await(1, SECONDS);                               // 상대가 바꾼 뒤에 물어요
        int seen = price;
        asked.countDown();
        assertEquals(200, seen);
    }
    // #endregion
}
