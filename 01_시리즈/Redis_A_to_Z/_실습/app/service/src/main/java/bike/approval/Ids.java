package bike.approval;

/** 승인 번호를 만드는 곳. 실습에서는 읽기 쉽게 R1, R2로 바꿔 끼워요. */
@FunctionalInterface
public interface Ids { String next(); }
