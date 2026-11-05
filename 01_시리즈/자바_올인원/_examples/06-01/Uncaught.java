/** 아무도 잡지 않은 예외: 조용히 넘어가지 않아요 */
public class Uncaught {
    static int average(int[] scores) {
        int sum = 0;
        for (int s : scores) sum += s;
        return sum / scores.length;                 // 길이 0이면?
    }
    public static void main(String[] args) throws Exception {
        Thread worker = new Thread(() -> {
            System.out.println("worker: 평균 = " + average(new int[0]));
        }, "worker");
        worker.start();
        worker.join();
        System.out.println("main: worker가 죽어도 main은 계속 돌아요");
        if (args.length > 0 && args[0].equals("worker-only")) return;   // worker만 실패하고 끝내 보기
        System.out.println("main: 이제 main에서 같은 실수를 하면?");
        System.out.println(average(new int[0]));
        System.out.println("이 줄은 실행되지 않아요");
    }
}
