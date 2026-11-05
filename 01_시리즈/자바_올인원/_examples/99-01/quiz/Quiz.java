import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class Quiz {
    public static void main(String[] args) {
        List<String> w = List.of("자바", "Java", "GC", "java", "가비지", "_", "2진수");
        List<String> a = new ArrayList<>(w);
        Collections.sort(a);
        List<String> b = new ArrayList<>(w);
        b.sort(String.CASE_INSENSITIVE_ORDER);
        List<String> c = new ArrayList<>(w);
        c.sort(Collator.getInstance(Locale.KOREAN));
        System.out.println(a);
        System.out.println(b);
        System.out.println(c);

        char ch = '힙';
        System.out.println("ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ".charAt((ch - 0xAC00) / 588) + " " + (int) 'A' + " " + (int) '_' + " " + (int) 'a');
    }
}
