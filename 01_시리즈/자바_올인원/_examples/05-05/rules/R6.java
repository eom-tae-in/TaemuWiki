// 같은 범위에 이미 있는 지역 변수 이름은 패턴 변수로 못 써요 (필드는 가릴 수 있음)
class R6 {
    void test(Object o) {
        String s = "이미 있음";
        if (o instanceof String s) System.out.println(s);
    }
}
