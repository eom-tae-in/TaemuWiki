// 항상 거짓인 가드는 오류 / default 뒤에 패턴이 오면 오류
class R9 {
    String a(Object o) {
        return switch (o) {
            case String s when false -> "절대 안 옴";
            default -> "기타";
        };
    }
    String b(Object o) {
        return switch (o) {
            default       -> "기타";
            case String s -> "문자열";
        };
    }
}
