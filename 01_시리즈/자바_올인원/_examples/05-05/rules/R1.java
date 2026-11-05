// || 오른쪽에서는 패턴 변수를 쓸 수 없어요 (왼쪽이 거짓이어야 오른쪽이 실행되니까)
class R1 {
    boolean test(Object o) { return o instanceof String s || s.isEmpty(); }
}
