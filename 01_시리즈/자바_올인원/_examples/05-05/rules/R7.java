// 항상 참인 패턴(식의 타입이 패턴 타입의 하위 타입): JDK 21부터 허용
class R7 {
    boolean test(String str) { return str instanceof CharSequence cs && cs.length() > 0; }
}
