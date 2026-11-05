/** 13-06 퀴즈 2 확인: 재진입과 무엇을 잠그는지 */
public class Quiz {
    static synchronized boolean inStatic() { return Thread.holdsLock(Quiz.class); }

    public static void main(String[] args) {
        Object o = new Object();
        synchronized (o) {
            System.out.print(Thread.holdsLock(o) + " ");
            synchronized (o) { System.out.print(Thread.holdsLock(o) + " "); }
            System.out.print(Thread.holdsLock(o) + " ");
        }
        System.out.print(Thread.holdsLock(o) + " ");
        System.out.println(Thread.holdsLock(Quiz.class) + " " + inStatic());
    }
}
