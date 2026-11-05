// 02-06 — main의 args는 명령줄에서 넘긴 값들이에요
public class Args {
    public static void main(String[] args) {
        System.out.println("받은 개수: " + args.length);
        for (int i = 0; i < args.length; i++) {
            System.out.println("args[" + i + "] = " + args[i]);
        }
    }
}
