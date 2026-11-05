import java.util.*;
/** 04-20 🔬 — List.copyOf는 이미 불변이면 복사하지 않는다, null은 거부: java CopyOfCheck.java */
public class CopyOfCheck { public static void main(String[] a) {
  List<Integer> im = List.of(1, 2);
  System.out.println("List.copyOf(불변) == 원본? " + (List.copyOf(im) == im));
  System.out.println("List.copyOf(가변) == 원본? " + (List.copyOf(new ArrayList<>(im)) == im));
  try { List.copyOf(Arrays.asList("a", null)); } catch (NullPointerException e) { System.out.println("null 포함 → NPE"); }
  List<Integer> unmod = Collections.unmodifiableList(new ArrayList<>(im));
  System.out.println("List.copyOf(unmodifiableList 창) == 창? " + (List.copyOf(unmod) == unmod));
}}
