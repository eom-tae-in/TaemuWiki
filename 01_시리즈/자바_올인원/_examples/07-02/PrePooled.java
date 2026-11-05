/**
 * 우리가 리터럴로 쓴 적 없는데도 풀에 이미 있는 문자열이 있을까?
 * (이 파일에는 "java"·"kotlin" 리터럴이 없어요 — 조각을 실행 중에 이어 붙여 만들어요)
 *   java -cp out PrePooled              → CDS 아카이브의 문자열이 이미 풀에 있음
 *   java -Xshare:off -cp out PrePooled  → CDS를 끄면?
 */
public class PrePooled {
    static void check(String s) {
        boolean already = s.intern() != s;      // 풀의 대표가 내가 아니라면, 누군가 먼저 넣어 둔 것
        System.out.printf("%-8s 이미 풀에 있었나? %b%n", s, already);
    }
    public static void main(String[] args) {
        check(new StringBuilder("ja").append("va").toString());
        check(new StringBuilder("String").toString());
        check(new StringBuilder("kot").append("lin").toString());
        check(new StringBuilder("태").append("인").toString());
    }
}
