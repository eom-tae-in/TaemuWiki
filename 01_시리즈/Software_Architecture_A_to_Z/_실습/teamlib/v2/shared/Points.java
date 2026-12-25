package shared;

public class Points {
    public static String show(int points, String lang) {
        return lang.equals("en") ? points + " P" : points + "점";
    }
}
