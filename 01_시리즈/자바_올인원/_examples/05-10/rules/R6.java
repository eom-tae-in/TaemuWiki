// 요소 값은 컴파일 시점 상수여야 해요
class R6 {
    static String dynamic = "x";
    @SuppressWarnings(dynamic) void m() {}
}
