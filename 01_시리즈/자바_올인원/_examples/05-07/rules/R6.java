// 레코드 패턴 뒤에 이름 붙이기(JDK 19 Preview)도 21에서 빠졌어요
class R6 {
    record Point(int x, int y) {}
    String t(Object o) {
        return switch (o) {
            case Point(int x, int y) p -> p.toString();
            default -> "";
        };
    }
}
