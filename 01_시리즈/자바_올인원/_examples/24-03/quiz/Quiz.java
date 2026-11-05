import java.io.*;
import java.util.*;

public class Quiz {
    record Point(int x, int y) implements Serializable {
        Point { System.out.print("P(" + x + "," + y + ") "); }
    }

    static class Box implements Serializable {
        int v = 1;
        Box() { System.out.print("Box() "); v = 2; }
        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            System.out.print("rO(" + v + ") ");
        }
    }

    static byte[] ser(Object o) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(b)) { out.writeObject(o); }
        return b.toByteArray();
    }

    static Object read(byte[] b, ObjectInputFilter f) throws Exception {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(b))) {
            if (f != null) in.setObjectInputFilter(f);
            return in.readObject();
        }
    }

    public static void main(String[] args) throws Exception {
        byte[] b = ser(new ArrayList<>(List.of(new Point(1, 2), new Box())));
        System.out.println();
        List<?> l = (List<?>) read(b, null);
        System.out.println(l.size());
        try { read(b, ObjectInputFilter.Config.createFilter("java.base/*;Quiz$Point;!*")); }
        catch (InvalidClassException e) { System.out.println("rejected"); }
    }
}
