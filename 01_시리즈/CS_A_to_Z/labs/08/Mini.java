import java.util.*;

/** 식 하나를 토큰 → 나무(AST) → 명령 → 실행 결과까지 따라가는 아주 작은 언어예요. */
public class Mini {
    // region lexer
    record Token(String kind, String text) {
        public String toString() { return kind + "(" + text + ")"; }
    }

    static List<Token> lex(String s) {
        var out = new ArrayList<Token>();
        for (int i = 0; i < s.length(); ) {
            char c = s.charAt(i);
            int start = i;
            if (c == ' ') { i++; continue; }
            if (Character.isLetter(c)) {                                  // 이름: 글자로 시작하고 글자나 숫자가 이어짐
                while (i < s.length() && Character.isLetterOrDigit(s.charAt(i))) i++;
                out.add(new Token("이름", s.substring(start, i)));
            } else if (Character.isDigit(c)) {                            // 수: 숫자가 이어짐
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
                out.add(new Token("수", s.substring(start, i)));
            } else if ("+*()".indexOf(c) >= 0) {
                i++;
                out.add(new Token("기호", String.valueOf(c)));
            } else throw new IllegalArgumentException("어휘 오류: " + (i + 1) + "번째 글자 '" + c + "'");
        }
        return out;
    }
    // endregion

    // region parser
    sealed interface Node permits Num, Name, Bin {}
    record Num(int value) implements Node {}
    record Name(String id) implements Node {}
    record Bin(char op, Node left, Node right) implements Node {}

    static class Parser {
        final List<Token> tokens; int at = 0;
        Parser(List<Token> tokens) { this.tokens = tokens; }

        Node parse() {
            Node n = sum();
            if (at < tokens.size()) throw new IllegalArgumentException("구문 오류: " + tokens.get(at) + " 앞에서 식이 끝났어야 해요");
            return n;
        }
        Node sum() {                                                      // 합 = 곱 ("+" 곱)*
            Node left = product();
            while (peek("+")) { at++; left = new Bin('+', left, product()); }
            return left;
        }
        Node product() {                                                  // 곱 = 값 ("*" 값)*
            Node left = atom();
            while (peek("*")) { at++; left = new Bin('*', left, atom()); }
            return left;
        }
        Node atom() {                                                     // 값 = 수 | 이름 | "(" 합 ")"
            if (at == tokens.size()) throw new IllegalArgumentException("구문 오류: 값이 올 자리에서 식이 끝났어요");
            Token t = tokens.get(at++);
            if (t.kind().equals("수")) return new Num(Integer.parseInt(t.text()));
            if (t.kind().equals("이름")) return new Name(t.text());
            if (t.text().equals("(")) {
                Node inside = sum();
                if (!peek(")")) throw new IllegalArgumentException("구문 오류: 닫는 괄호가 없어요");
                at++;
                return inside;
            }
            throw new IllegalArgumentException("구문 오류: 값이 올 자리에 " + t);
        }
        boolean peek(String text) { return at < tokens.size() && tokens.get(at).text().equals(text); }
    }
    // endregion

    // region compile
    static void compile(Node n, List<String> code) {
        switch (n) {
            case Num(int v) -> code.add("push " + v);
            case Name(String id) -> code.add("load " + id);
            case Bin(char op, Node l, Node r) -> {
                compile(l, code);
                compile(r, code);                                         // 두 값이 스택에 쌓인 뒤에
                code.add(op == '+' ? "add" : "mul");                      // 연산이 둘을 꺼내 결과를 넣어요
            }
        }
    }

    static int run(List<String> code, Map<String, Integer> variables) {
        var stack = new ArrayDeque<Integer>();
        for (String line : code) {
            String[] p = line.split(" ");
            switch (p[0]) {
                case "push" -> stack.push(Integer.parseInt(p[1]));
                case "load" -> {
                    Integer v = variables.get(p[1]);
                    if (v == null) throw new IllegalStateException("이름 오류: " + p[1] + "이(가) 무엇인지 몰라요");
                    stack.push(v);
                }
                case "add" -> stack.push(stack.pop() + stack.pop());
                case "mul" -> stack.push(stack.pop() * stack.pop());
            }
            System.out.printf("    %-13s 스택(위→아래) %s%n", line, stack);
        }
        return stack.pop();
    }
    // endregion

    static void draw(Node n, String indent) {
        switch (n) {
            case Num(int v) -> System.out.println(indent + v);
            case Name(String id) -> System.out.println(indent + id);
            case Bin(char op, Node l, Node r) -> { System.out.println(indent + op); draw(l, indent + "  "); draw(r, indent + "  "); }
        }
    }

    public static void main(String[] args) {
        String source = "version + 2 * 3";
        System.out.println("[1] 소스     " + source);
        var tokens = lex(source);
        System.out.println("[2] 토큰     " + tokens);
        Node tree = new Parser(tokens).parse();
        System.out.println("[3] 나무"); draw(tree, "    ");
        var code = new ArrayList<String>();
        compile(tree, code);
        System.out.println("[4] 명령과 실행 (version = 7)");
        System.out.println("    결과 " + run(code, Map.of("version", 7)));
        System.out.println("[5] 어느 단계에서 거절될까요?");
        for (String bad : List.of("version # 1", "version + * 3", "speed + 1")) {
            try {
                var c = new ArrayList<String>();
                compile(new Parser(lex(bad)).parse(), c);
                var quiet = System.out; System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
                try { run(c, Map.of("version", 7)); } finally { System.setOut(quiet); }
            } catch (RuntimeException e) { System.out.printf("    %-14s %s%n", bad, e.getMessage()); }
        }
    }
}
