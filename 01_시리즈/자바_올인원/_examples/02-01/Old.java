/** 02-01 실습 2 — 옛날 방식으로 만든 클래스가 최신 JVM에서도 돌까? */
public class Old {
    public static void main(String[] args) {
        java.util.Vector<String> v = new java.util.Vector<>();   // 자바 1.0부터 있던 클래스
        v.add("1996년의 클래스가");
        v.add("오늘의 JVM에서도 돌아요");
        System.out.println(String.join(" ", v));
    }
}
