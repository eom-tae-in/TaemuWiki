/** 텍스트 블록 안의 이스케이프 */
public class Escapes {
    static String show(String s) { return s.replace(" ", "·").replace("\n", "⏎"); }

    public static void main(String[] args) {
        String longLine = """
            이 문장은 소스에서는 두 줄이지만 \
            결과는 한 줄이에요""";
        String keepSpace = """
            a\s
            b  \s
            """;
        String quotes = """
            그는 "안녕"이라고 했고, 따옴표 세 개는 \""" 이렇게 써요.""";
        String tab = """
            이름\t나이""";
        System.out.println("① \\ 줄 잇기   : " + show(longLine));
        System.out.println("② \\s 공백 지킴 : " + show(keepSpace));
        System.out.println("③ 따옴표      : " + quotes);
        System.out.println("④ \\t         : " + tab.replace("\t", "→"));

        // 텍스트 블록은 컴파일 타임 상수 — 같은 내용의 리터럴과 같은 객체예요
        String tb = """
            hello""";
        System.out.println("⑤ \"\"\"hello\"\"\" == \"hello\" ? " + (tb == "hello"));

        // 실행 중에 같은 처리를 하는 메서드(15+)
        String raw = "    a\n      b\n    ";
        System.out.println("⑥ stripIndent(): " + show(raw.stripIndent()) + " / translateEscapes(): " + "x\\ty".translateEscapes().replace("\t", "→"));
    }
}
