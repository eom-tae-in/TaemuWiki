// 부정 검사 뒤에 조기 반환(return/throw)이 없으면, if 뒤에서 패턴 변수를 못 써요
class R5 {
    String test(Object o) {
        if (!(o instanceof String s)) {
            System.out.println("문자열 아님");      // return이 없음!
        }
        return s.toUpperCase();
    }
}
