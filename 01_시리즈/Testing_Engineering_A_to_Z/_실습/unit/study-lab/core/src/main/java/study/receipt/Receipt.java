package study.receipt;

/** 오래전부터 돌고 있는 영수증 글. 네 가지 상태를 -Dreceipt로 골라요. */
public class Receipt {
    static final String VERSION = System.getProperty("receipt", "legacy");

    public static String line(long over) {
        return switch (VERSION) {
            case "tidy" -> tidy(over);
            case "fixed" -> fixed(over);
            case "sloppy" -> sloppy(over);
            default -> legacy(over);
        };
    }

    // #region legacy
    static String legacy(long s) {
        String r = "초과 " + s + "초: ";
        long n = 0;
        if (s != 0) { n = s / 600; n = n + 1; }
        if (n == 0) r = r + "무료";
        else { r = r + n + "구간 "; r = r + (n * 200) + "원"; }
        return r;
    }
    // #endregion

    // #region words
    static String words(long blocks) { return blocks == 0 ? "무료" : blocks + "구간 " + blocks * 200 + "원"; }
    // #endregion

    // #region tidy
    static String tidy(long over) {
        long blocks = over == 0 ? 0 : 1 + over / 600;          // 이상해도 그대로 옮겨요
        return "초과 " + over + "초: " + words(blocks);
    }
    // #endregion

    // #region fixed
    static String fixed(long over) {
        long blocks = over == 0 ? 0 : 1 + (over - 1) / 600;
        return "초과 " + over + "초: " + words(blocks);
    }
    // #endregion

    // #region sloppy
    static String sloppy(long over) {
        long blocks = 1 + (over - 1) / 600;                    // "0은 따로 볼 필요 없겠지"
        return "초과 " + over + "초: " + words(blocks);
    }
    // #endregion
}
