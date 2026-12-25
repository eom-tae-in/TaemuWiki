package common;

public final class AreaId {
    public static final int MAX = 1;
    public static String check(String id) {
        if (id.length() > MAX) throw new IllegalArgumentException(id);
        return id;
    }
}
