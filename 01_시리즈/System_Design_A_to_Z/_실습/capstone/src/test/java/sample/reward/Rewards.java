package sample.reward;

import sample.rental.internal.FareTable;

// #region peek
/** 보상 모듈이 대여 모듈의 속을 들여다봐요. */
public class Rewards {
    private final FareTable fares = new FareTable();   // sample.rental.internal의 클래스
    public int grant(long ride) { return fares.wonFor(ride) / 10; }
}
// #endregion
