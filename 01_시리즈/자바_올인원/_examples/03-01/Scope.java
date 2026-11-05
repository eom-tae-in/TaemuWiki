/**
 * 03-01 실습 — 스코프와 지역 변수 칸의 재사용
 *   javac -g -d out Scope.java && javap -c -l -cp out Scope
 */
public class Scope {
    static int count = 100;                    // 필드

    public static void main(String[] args) {
        {
            int a = 1;                          // a의 스코프는 이 블록 끝까지
            System.out.println(a);
        }
        {
            int b = 2;                          // a가 쓰던 칸을 b가 다시 써요
            System.out.println(b);
        }
        int count = 5;                          // 필드 count를 가려요(섀도잉)
        System.out.println(count + " / " + Scope.count);
        for (int i = 0; i < 2; i++) { }         // i는 for 안에서만
        // System.out.println(i);               // ❌ cannot find symbol
        // { int count = 7; }                   // ❌ variable count is already defined
    }
}
