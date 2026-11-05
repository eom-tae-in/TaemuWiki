// 검사가 "거짓"인 쪽(else)에서는 패턴 변수가 없어요
class R2 {
    int test(Object o) {
        if (o instanceof String s) return 1;
        else return s.length();
    }
}
