import java.io.*;
import java.nio.file.*;

/** 버전 실험 도구: java Store write 파일 | read 파일 | uid */
public class Store {
    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "write" -> { try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(Path.of(a[1])))) { out.writeObject(new Member("kim", 30)); } System.out.println("썼음"); }
            case "read" -> {
                try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(Path.of(a[1])))) { System.out.println("읽음 → " + in.readObject()); }
                catch (InvalidClassException e) { System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage()); }
            }
            case "uid" -> System.out.println(ObjectStreamClass.lookup(Member.class).getSerialVersionUID());
            default -> throw new IllegalArgumentException(a[0]);
        }
    }
}
