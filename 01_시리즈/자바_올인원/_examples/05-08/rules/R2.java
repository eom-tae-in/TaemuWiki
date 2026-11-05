// 무조건 패턴(case int i) 뒤의 상수는 지배당해요 → 상수를 먼저
class R2 {
    String t(int v) {
        return switch (v) {
            case int i -> "아무 int";
            case 1     -> "하나";
        };
    }
}
