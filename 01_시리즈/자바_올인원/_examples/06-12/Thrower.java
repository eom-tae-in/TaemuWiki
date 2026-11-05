public class Thrower {
    public static void main(String[] a) throws Exception {
        long n = 0;
        long end = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < end) {
            try { Integer.parseInt("x" + n); } catch (NumberFormatException e) { n++; }
        }
        System.out.println("던진 예외: " + n);
    }
}
