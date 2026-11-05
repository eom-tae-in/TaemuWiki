// 컴파일 오류가 나는 예제 — javac rules/UnicodeEscape.java
// 유니코드 이스케이프(A 같은 것)는 javac가 "토큰으로 나누기 전에" 먼저 바꿔요.
public class UnicodeEscape {
    public static void main(String[] args) {
        char ok = 'A';           // 'A' — 문제없음
        char newline = '\u000a';      // ❌ 줄바꿈으로 먼저 바뀌어서 '(줄바꿈)' → 닫히지 않은 문자 리터럴
        System.out.println(ok);
    }
}
