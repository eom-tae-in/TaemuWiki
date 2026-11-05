// 지배(dominance): 넓은 패턴이 먼저 오면 뒤의 좁은 패턴은 절대 실행될 수 없어요
class R1 {
    String t(Object o) {
        return switch (o) {
            case CharSequence cs -> "글자들";
            case String s        -> "문자열";      // String은 CharSequence → 여기 올 일이 없음
            default              -> "기타";
        };
    }
}
