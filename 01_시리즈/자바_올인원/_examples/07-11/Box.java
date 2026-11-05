/** javap으로 볼 것: 박싱·언박싱은 javac가 끼워 넣는 메서드 호출이에요 */
public class Box {
    static int demo(Integer boxed) {
        Integer x = 42;          // Integer.valueOf(42)
        int y = boxed;           // boxed.intValue()
        return x + y;            // x.intValue() + y
    }
    public static void main(String[] args) { System.out.println(demo(8)); }
}
