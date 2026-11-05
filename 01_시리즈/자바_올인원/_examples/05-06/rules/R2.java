// 가드 없는 패턴은 같은 타입의 가드 있는 패턴을 지배해요
class R2 {
    String t(Object o) {
        return switch (o) {
            case String s                  -> "문자열";
            case String s when s.isEmpty() -> "빈 문자열";   // 위에서 이미 다 가져감
            default                        -> "기타";
        };
    }
}
