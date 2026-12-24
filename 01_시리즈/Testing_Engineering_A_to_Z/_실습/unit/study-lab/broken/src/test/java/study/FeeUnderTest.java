package study;

/** 검사받는 쪽(SUT)을 바꿔 끼우는 스위치. -Dfee=wrong이면 600초를 두 구간으로 세는 틀린 구현이에요. */
public final class FeeUnderTest {
    private static final boolean WRONG = "wrong".equals(System.getProperty("fee"));

    private FeeUnderTest() {}

    public static long price(long overSeconds) {
        if (!WRONG) return FeePolicy.price(overSeconds);
        return overSeconds == 0 ? 0 : 200 * (1 + overSeconds / 600);
    }
}
