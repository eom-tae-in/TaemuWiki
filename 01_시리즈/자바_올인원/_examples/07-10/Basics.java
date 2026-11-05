import java.util.regex.*;

/** Pattern·Matcher 기본기 */
public class Basics {
    static final Pattern DATE = Pattern.compile("(?<year>\\d{4})-(?<month>\\d{2})-(?<day>\\d{2})");

    public static void main(String[] args) {
        String text = "배포: 2026-10-23, 회고: 2026-11-02";

        Matcher m = DATE.matcher(text);
        System.out.println("① matches=" + m.matches() + ", lookingAt=" + DATE.matcher(text).lookingAt()
                + ", find=" + DATE.matcher(text).find());

        m = DATE.matcher(text);
        while (m.find()) {
            System.out.println("② 찾음 [" + m.start() + "," + m.end() + ") " + m.group()
                    + " → 연 " + m.group("year") + ", 월 " + m.group(2) + ", 일 " + m.group("day"));
        }

        System.out.println("③ 바꾸기($ 참조): " + DATE.matcher(text).replaceAll("${day}/${month}/${year}"));
        System.out.println("④ 바꾸기(함수, 9+): " + DATE.matcher(text).replaceAll(r -> r.group(2) + "월 " + Integer.parseInt(r.group(3)) + "일"));
        System.out.println("⑤ results() 스트림(9+): " + DATE.matcher(text).results().map(MatchResult::group).toList());

        Pattern word = Pattern.compile("java", Pattern.CASE_INSENSITIVE);
        System.out.println("⑥ 대소문자 무시: " + word.matcher("Java JAVA jAvA").results().count() + "개");

        String multi = "first\nsecond\nthird";
        System.out.println("⑦ ^로 시작하는 줄 — 기본: " + Pattern.compile("^\\w+").matcher(multi).results().count()
                + "개, MULTILINE: " + Pattern.compile("^\\w+", Pattern.MULTILINE).matcher(multi).results().count() + "개");
        System.out.println("⑧ . 은 줄바꿈 제외 — 기본: " + Pattern.compile("first.second").matcher(multi).find()
                + ", DOTALL: " + Pattern.compile("first.second", Pattern.DOTALL).matcher(multi).find());
        System.out.println("⑨ asMatchPredicate(11+): " + Pattern.compile("\\d+").asMatchPredicate().test("123")
                + ", asPredicate(find): " + Pattern.compile("\\d+").asPredicate().test("abc123"));
    }
}
