package ch46.reactstats;

import ch46.Bus;
import ch46.Parts;

/** 통계. 열린 횟수를 세요. */
public class Stats {
    public Stats(Bus bus, Parts parts) { bus.on("자물쇠가 열림", id -> parts.stats++); }
}
