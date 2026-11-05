import java.io.*;
import java.util.*;

/** 11-06 ⑨ — 직렬화한 람다를 코드가 바뀐 뒤 되살리기. v4: 같은 메서드 안, 앞쪽에 직렬화 람다 하나를 추가한 코드 */
public class SortPref {
    static Comparator<String> byLength() {
        Comparator<String> unused = (Comparator<String> & Serializable) (a, b) -> 0;
        return (Comparator<String> & Serializable) (a, b) -> a.length() - b.length();
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        if (args[0].equals("save")) {
            try (var out = new ObjectOutputStream(new FileOutputStream(args[1]))) { out.writeObject(byLength()); }
            System.out.println("저장: " + byLength().getClass().getName().replaceAll("/.*", "/…"));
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
