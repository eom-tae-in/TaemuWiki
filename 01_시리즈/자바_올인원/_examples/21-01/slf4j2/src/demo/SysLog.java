package demo;

public class SysLog {
    public static void main(String[] a) {
        System.Logger log = System.getLogger("com.shop.pay");
        System.out.println("구현: " + log.getClass().getName());
        log.log(System.Logger.Level.INFO, "결제 {0}원 승인", 12000);
    }
}
