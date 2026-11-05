/** 자주 쓰는 편집 API와 비교의 함정 */
public class Api {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder("Hello World");
        sb.insert(5, ",");                    // Hello, World
        sb.replace(7, 12, "Java");            // Hello, Java
        sb.append('!').append(25);            // Hello, Java!25
        sb.deleteCharAt(sb.length() - 1);     // Hello, Java!2
        sb.delete(sb.length() - 1, sb.length()); // Hello, Java!
        sb.setCharAt(0, 'h');
        System.out.println("① " + sb + " (length " + sb.length() + ")");
        System.out.println("② reverse: " + new StringBuilder("가나😀").reverse());
        System.out.println("③ repeat(21+): " + new StringBuilder().repeat("ab", 3).repeat('-', 4));

        StringBuilder a = new StringBuilder("same"), b = new StringBuilder("same");
        System.out.println("④ a.equals(b)=" + a.equals(b) + ", a.compareTo(b)==0 → " + (a.compareTo(b) == 0)
                + ", \"same\".contentEquals(a)=" + "same".contentEquals(a)
                + ", a.toString().equals(b.toString())=" + a.toString().equals(b.toString()));

        // 메서드 체이닝은 "같은 객체"를 돌려줘요
        StringBuilder c = new StringBuilder();
        StringBuilder d = c.append("x");
        System.out.println("⑤ append가 돌려준 건 같은 객체? " + (c == d));
    }
}
