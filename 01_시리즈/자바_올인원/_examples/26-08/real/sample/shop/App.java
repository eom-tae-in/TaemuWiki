package shop;

import com.google.common.base.Joiner;

/** DexLab이 R8로 줄여 볼 작은 앱: 구아바에서 Joiner 하나만 써요 */
public class App {
    public static void main(String[] args) throws Exception {
        System.out.println(Joiner.on(",").join("a", "b"));
        String name = args.length > 0 ? args[0] : "shop.CouponPlugin";          // 설정 파일에서 읽은 이름이라고 생각해요
        try { System.out.println(((Runnable) Class.forName(name).getDeclaredConstructor().newInstance()).getClass().getSimpleName() + " 찾음"); }
        catch (ClassNotFoundException e) { System.out.println("ClassNotFoundException: " + e.getMessage()); }
        try { discount(0); } catch (ArithmeticException e) { StackTraceElement t = e.getStackTrace()[0]; System.out.println("스택: " + t); }
    }
    static int discount(int rate) { return Integer.parseInt("100") / rate; }
    static String neverCalled() { return "아무도 부르지 않는 메서드"; }
}

class CouponPlugin implements Runnable {
    CouponPlugin() { }
    @Override public void run() { }
}
