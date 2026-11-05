// 타입 패턴과 상수: 같은 타입의 타입 패턴 뒤에 상수 라벨이 오면 지배당해요
class R3 {
    String a(Integer n) {
        return switch (n) {
            case Integer i when i > 100 -> "큼";    // 가드 있는 패턴 뒤의 상수는 OK
            case 1                      -> "하나";
            case Integer i              -> "그 밖";
        };
    }
    String b(Integer n) {
        return switch (n) {
            case Integer i -> "아무 정수";
            case 1         -> "하나";              // 오류
        };
    }
}
