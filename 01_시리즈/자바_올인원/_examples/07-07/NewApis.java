/** JDK 11 이후에 추가된 메서드들 */
public class NewApis {
    public static void main(String[] args) {
        String messy = "\u3000 hello \t\n";
        System.out.println("① trim: [" + messy.trim() + "]  strip: [" + messy.strip() + "]  ← U+3000(전각 공백)");
        System.out.println("② \"\".isEmpty()=" + "".isEmpty() + "  \"  \".isEmpty()=" + "  ".isEmpty()
                + "  \"  \".isBlank()=" + "  ".isBlank() + "  \"\\u00A0\".isBlank()=" + "\u00A0".isBlank());
        String text = "a\r\nb\rc\nd";                                   // 윈도(\r\n)·옛 맥(\r)·유닉스(\n) 줄바꿈이 섞임
        System.out.println("③ lines(): " + text.lines().toList() + "  vs split(\"\\n\"): "
                + java.util.Arrays.stream(text.split("\n")).map(x -> x.replace("\r", "\\r")).toList());
        System.out.println("④ \"=\".repeat(10) = " + "=".repeat(10));
        System.out.print("⑤ indent(4):\n" + "line1\nline2".indent(4));
        System.out.println("⑥ transform: " + " 42 ".transform(String::strip).transform(Integer::parseInt) * 2);
        System.out.println("⑦ formatted: " + "%s님 %,d원".formatted("태인", 1234567));
        System.out.println("⑧ translateEscapes: " + "탭\\t끝".translateEscapes() + " / stripIndent: ["
                + "   a\n     b".stripIndent().replace("\n", "⏎") + "]");
    }
}
