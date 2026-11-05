import java.lang.reflect.Field;

public class Quiz {
    static class Box {
        final int a = 1;          // 상수 변수
        final Integer b = 2;
        final int c;
        Box() { c = 3; }
    }

    public static void main(String[] args) throws Exception {
        Box box = new Box();
        for (String name : new String[] { "a", "b", "c" }) {
            Field f = Box.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(box, 9);
        }
        System.out.println(box.a + " " + box.b + " " + box.c + " " + Box.class.getDeclaredField("a").getInt(box));
    }
}
