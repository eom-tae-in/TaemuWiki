package shared;

public class Points {
    /** 옛 부름. 모두 옮기면 지워요. */
    @Deprecated
    public static String show(int points) {
        return show(points, "ko");
    }
    public static String show(int points, String lang) {
        return lang.equals("en") ? points + " P" : points + "점";
    }
}
