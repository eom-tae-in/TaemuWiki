package ch19.slice.returnbike;

/** 규칙이 커져서 따로 뗀 요금. 이 폴더 밖에서는 몰라요. */
final class Fee {
    static int of(int minutes) { return Math.max(0, minutes - 30) * 10; }
}
