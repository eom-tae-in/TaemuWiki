import java.text.BreakIterator;
import java.util.regex.*;

/** 눈에 보이는 글자(그래핌 클러스터) 세기 */
public class Graphemes {
    static int byRegex(String s) { Matcher m = Pattern.compile("\\X").matcher(s); int n = 0; while (m.find()) n++; return n; }
    static int byBreakIterator(String s) {
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(s);
        int n = 0;
        while (it.next() != BreakIterator.DONE) n++;
        return n;
    }

    public static void main(String[] args) {
        String[] samples = {"가족👨‍👩‍👧", "🇰🇷", "👍🏽", "한글", java.text.Normalizer.normalize("한글", java.text.Normalizer.Form.NFD)};
        String[] labels = {"\"가족👨‍👩‍👧\"", "국기 🇰🇷", "피부색 👍🏽", "한글(NFC)", "한글(NFD)"};
        for (int i = 0; i < samples.length; i++) {
            String s = samples[i];
            System.out.printf("%-14s length=%2d  codePoints=%2d  \\X=%d  BreakIterator=%d%n", labels[i],
                    s.length(), s.codePointCount(0, s.length()), byRegex(s), byBreakIterator(s));
        }
    }
}
