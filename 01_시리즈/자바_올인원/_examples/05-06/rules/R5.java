// 무조건 패턴(case Object o)과 default를 함께 쓸 수 없어요
class R5 {
    String t(Object o) {
        return switch (o) {
            case String s -> "문자열";
            case Object x -> "나머지";
            default       -> "기본";
        };
    }
}
