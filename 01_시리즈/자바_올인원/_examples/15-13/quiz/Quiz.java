public class Quiz {
    public static void main(String[] args) {
        String a = new StringBuilder("q15-").append("meta").toString();   // 실행 중에 만든 문자열(풀에 없음)
        String b = a.intern();
        String c = "q15-meta";                                           // 리터럴
        String e = "q15-perm";
        String d = new StringBuilder("q15-").append("perm").toString();
        System.out.println((a == b) + " " + (b == c) + " " + (d.intern() == d) + " " + (d.intern() == e));
    }
}
