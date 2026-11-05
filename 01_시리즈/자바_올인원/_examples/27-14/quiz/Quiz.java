import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public class Quiz {
    static class Cfg {
        private final int port;
        Cfg(int p) { port = p; }
        int port() { return port; }
    }
    record Point(int x, int y) { }
    static final String NAME = new String("app");

    public static void main(String[] args) throws Exception {
        Cfg c = new Cfg(8080);
        Field f = Cfg.class.getDeclaredField("port");
        f.setAccessible(true);
        f.setInt(c, 9090);
        System.out.println(c.port() + " " + f.getInt(c) + " " + Modifier.isFinal(f.getModifiers()));

        String r1, r2;
        try {
            Field s = Quiz.class.getDeclaredField("NAME");
            s.setAccessible(true);
            s.set(null, "x");
            r1 = "changed";
        } catch (IllegalAccessException e) { r1 = "IAE"; }
        try {
            Field p = Point.class.getDeclaredField("x");
            p.setAccessible(true);
            p.setInt(new Point(1, 2), 5);
            r2 = "changed";
        } catch (IllegalAccessException e) { r2 = "IAE"; }
        System.out.println(r1 + " " + r2 + " " + NAME);

        System.out.println(Point.class.isRecord() + " " + Modifier.isFinal(Point.class.getDeclaredField("x").getModifiers()));
    }
}
