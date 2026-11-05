public class Quiz {
    static int counter;
    static ThreadLocal<int[]> perThread = ThreadLocal.withInitial(() -> new int[1]);

    static int work(int n) {
        int local = 0;
        for (int i = 0; i < n; i++) { local++; counter++; perThread.get()[0]++; }
        return local;
    }

    public static void main(String[] args) throws Exception {
        int[] fromT = new int[2];
        Thread t = new Thread(() -> { fromT[0] = work(3); fromT[1] = perThread.get()[0]; });
        t.start();
        t.join();
        int mine = work(2);
        System.out.println(fromT[0] + " " + fromT[1] + " " + mine + " " + perThread.get()[0] + " " + counter);
    }
}
