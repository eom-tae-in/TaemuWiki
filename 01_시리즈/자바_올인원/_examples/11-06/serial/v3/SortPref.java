import java.io.*;
import java.util.*;

/** 11-06 ⑨ — 직렬화한 람다를 코드가 바뀐 뒤 되살리기. v3: 감싼 메서드 이름만 바꾼 코드(byLength → lengthOrder) */
public class SortPref {
    static Comparator<String> lengthOrder() {
        return (Comparator<String> & Serializable) (a, b) -> a.length() - b.length();
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        if (args[0].equals("save")) {
            try (var out = new ObjectOutputStream(new FileOutputStream(args[1]))) { out.writeObject(lengthOrder()); }
            System.out.println("저장: " + lengthOrder().getClass().getName().replaceAll("/.*", "/…"));
        } else {
            try (var in = new ObjectInputStream(new FileInputStream(args[1]))) {
                var c = (Comparator<String>) in.readObject();
                var list = new ArrayList<>(List.of("ccc", "a", "bb"));
                list.sort(c);
                System.out.println("복원 성공: " + list);
            } catch (Exception e) {
                Throwable t = e; while (t.getCause() != null) t = t.getCause();
                System.out.println("복원 실패: " + e.getClass().getSimpleName() + " ← " + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }
    }
}
