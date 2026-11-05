/**
 * 03-01 실습 — 확정 할당: 컴파일러는 "모든 길"을 검사해요
 *   javac Definite.java   → 주석을 풀어 가며 오류 메시지를 확인해요
 */
public class Definite {
    static int field;                     // 필드는 기본값 0이 자동으로 들어가요

    public static void main(String[] args) {
        int score = args.length;          // 실행할 때 정해지는 값
        String grade;                     // 선언만 (아직 값 없음)

        if (score >= 1) {
            grade = "합격";
        } else {
            grade = "불합격";
        }
        System.out.println(grade);        // ✅ 모든 길에서 값이 들어갔어요

        int bonus;
        if (score >= 1) {
            bonus = 10;
        }
        // System.out.println(bonus);     // ❌ variable bonus might not have been initialized

        final int limit;                  // 빈 final (blank final)
        limit = 100;                      // ✅ 딱 한 번
        // limit = 200;                   // ❌ variable limit might already have been assigned

        int local;
        // System.out.println(local);     // ❌ 지역 변수에는 기본값이 없어요
        System.out.println(field);        // ✅ 0
    }
}
