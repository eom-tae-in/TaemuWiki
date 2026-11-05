// 비교: unchecked 예외는 선언도 처리도 강제되지 않아요 (오류 없음)
class R4 {
    int parse(String s) { return Integer.parseInt(s); }            // NumberFormatException 가능
    void check(int age) { if (age < 0) throw new IllegalArgumentException("나이는 음수 불가"); }
}
