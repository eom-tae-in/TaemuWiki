/** 승인 조건을 논리식으로 쓰고 진리표를 모두 찍는다. */
public class Approve {
    // region rule
    /** 승인 가능 = 로그인함 ∧ 지역 허용 ∧ 자전거 사용 가능 */
    static boolean canApprove(boolean login, boolean region, boolean available) {
        return login && region && available;
    }

    /** 거절 조건을 드모르간의 법칙으로 바꿔 쓴 것 */
    static boolean mustReject(boolean login, boolean region, boolean available) {
        return !login || !region || !available;
    }

    /** 흔한 실수: && 와 || 의 우선순위를 놓친 식 */
    static boolean wrong(boolean login, boolean region, boolean available) {
        return login && region || available;
    }
    // endregion

    public static void main(String[] args) {
        System.out.println("로그인  지역허용  사용가능 | 승인  거절  잘못된 식");
        int differ = 0;
        for (int i = 7; i >= 0; i--) {
            boolean l = (i & 4) != 0, r = (i & 2) != 0, a = (i & 1) != 0;
            if (canApprove(l, r, a) == mustReject(l, r, a)) throw new AssertionError("승인과 거절은 항상 반대여야 해요");
            boolean w = wrong(l, r, a); if (w != canApprove(l, r, a)) differ++;
            System.out.printf("  %s      %s      %s   |  %s     %s     %s%s%n", t(l), t(r), t(a), t(canApprove(l, r, a)), t(mustReject(l, r, a)), t(w), w != canApprove(l, r, a) ? "  ← 다름" : "");
        }
        System.out.println("잘못된 식이 다른 답을 낸 경우: " + differ + "가지");
    }
    static String t(boolean b) { return b ? "참 " : "거짓"; }
}
