/** 두 버전에 똑같이 돌리는 시험이에요. 인자로 C를 주면 새 지역의 시험도 해요. */
public class Checks {
    static int failed = 0;
    static void same(String what, Object expected, Object actual) {
        boolean ok = expected.equals(actual);
        if (!ok) { failed++; System.out.println("    실패 " + what + ": 기대 [" + expected + "], 실제 [" + actual + "]"); }
    }

    public static void main(String[] args) {
        same("A 첫 대여", "가능", Rental.check("A", 0, 3));
        same("A 두 번째", "한 대까지예요", Rental.check("A", 1, 12));
        same("A 요금 12분", 1200, Rental.fee("A", 12));
        same("A 안내", "1분에 100원이에요.", Rental.notice("A"));
        same("B 새벽", "새벽에는 쉬어요", Rental.check("B", 0, 3));
        same("B 두 번째", "가능", Rental.check("B", 1, 12));
        same("B 요금 12분", 200, Rental.fee("B", 12));
        same("B 안내", "처음 10분은 무료예요. 0시부터 5시까지는 빌릴 수 없어요.", Rental.notice("B"));
        if (args.length > 0) {
            same("C 두 번째", "한 대까지예요", Rental.check("C", 1, 12));
            same("C 요금 70분", 5000, Rental.fee("C", 70));
            same("C 안내", "1분에 100원이고 하루에 5,000원까지만 받아요.", Rental.notice("C"));
        }
        System.out.println("    " + (failed == 0 ? "모두 통과" : "실패 " + failed + "건"));
    }
}
