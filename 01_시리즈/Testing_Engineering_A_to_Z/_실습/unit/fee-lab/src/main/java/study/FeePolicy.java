package study;

public final class FeePolicy {
    private FeePolicy() {}

    public static long price(long overSeconds) {
        if (overSeconds < 0) throw new IllegalArgumentException("overSeconds");
        if (overSeconds == 0) return 0;
        return 200 * (1 + (overSeconds - 1) / 600);
    }
}
