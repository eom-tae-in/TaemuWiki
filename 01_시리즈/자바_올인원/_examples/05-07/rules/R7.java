// 기본형 컴포넌트에 다른 기본형 패턴: 기본형 패턴(Preview)이 필요
class R7 {
    record P(int x) {}
    boolean a(Object o) { return o instanceof P(long l); }
    boolean b(Object o) { return o instanceof P(Integer i); }
}
