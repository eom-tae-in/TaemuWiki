public class Quiz {
    static int x, y;            // 평범한 필드 (volatile 아님)

    public static void main(String[] args) throws Exception {
        x = 1;
        Thread t = new Thread(() -> {
            System.out.print(x + " ");
            y = x * 10;
        });
        x = 2;
        t.start();
        t.join();
        System.out.println(y);
    }
}
