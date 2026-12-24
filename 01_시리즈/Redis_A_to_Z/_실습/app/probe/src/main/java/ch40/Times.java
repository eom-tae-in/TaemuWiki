package ch40;

import java.util.Arrays;

/** 잰 시간(나노초)을 모아 평균과 백분위를 내요. */
public final class Times {
    // #region times
    public static double average(long[] ns) { return Arrays.stream(ns).average().orElseThrow() / 1e6; }

    /** 100명을 빠른 순서로 세웠을 때 p번째 사람이 기다린 시간. */
    public static double at(double p, long[] ns) {
        long[] s = ns.clone(); Arrays.sort(s);
        return s[(int) Math.ceil(p / 100 * s.length) - 1] / 1e6;
    }
    // #endregion
    private Times() { }
}
