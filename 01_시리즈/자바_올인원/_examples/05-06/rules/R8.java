// 가드에서는 effectively final인 지역 변수만 쓸 수 있어요 (람다와 같은 규칙)
class R8 {
    String t(Object o) {
        int limit = 10;
        limit++;
        return switch (o) {
            case Integer i when i > limit -> "큼";
            default -> "기타";
        };
    }
}
