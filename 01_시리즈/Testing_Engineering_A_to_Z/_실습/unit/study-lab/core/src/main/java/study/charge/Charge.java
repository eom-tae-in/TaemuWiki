package study.charge;

/** 원장 한 줄: 몇째 10분 구간에 얼마를 부과했나. */
public record Charge(int block, long won) {}
