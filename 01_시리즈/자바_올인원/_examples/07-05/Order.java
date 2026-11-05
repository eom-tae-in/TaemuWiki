/** 문자열로 바뀌는 "시점" — 연결 도중에 객체가 바뀌면? */
public class Order {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder("a");
        String s = "" + sb + sb.append("b");        // 왼쪽 sb는 "a"일 때 문자열이 되어야 해요(JLS)
        System.out.println(s);
    }
}
