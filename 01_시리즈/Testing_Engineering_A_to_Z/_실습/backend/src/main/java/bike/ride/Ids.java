package bike.ride;

/** 새 번호를 정해요. 명령은 D, 대여는 R, 이벤트는 E로 시작해요. */
public interface Ids { String next(String kind); }
