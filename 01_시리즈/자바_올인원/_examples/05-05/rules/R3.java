// 절대 성공할 수 없는 검사는 컴파일 오류
class R3 {
    boolean test(Integer i) { return i instanceof String s; }
}
