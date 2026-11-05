import module java.desktop;     // java.awt.List
import java.util.*;             // 와일드카드 import가 모듈 import를 가림 (24+)
public class M4 { public static void main(String[] a) { List<String> xs = new ArrayList<>(); System.out.println(xs.getClass().getInterfaces()[0]); } }
