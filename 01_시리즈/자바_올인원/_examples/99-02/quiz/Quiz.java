public class Quiz {
    public static void main(String[] args) {
        int x = 3;
        System.out.println(x + x++ * 2 + " " + x);
        System.out.println(1 + 2 + "3" + 4 * 5 + " " + (char) ('a' + 1) + 1);
        System.out.println((8 >> 1 + 1) + " " + (-8 >>> 30) + " " + (5 & 6 | 1 ^ 2));
        boolean t = true, f = false;
        System.out.println((t || f && f) + " " + (!t == f) + " " + (t ? f ? 1 : 2 : 3));
    }
}
