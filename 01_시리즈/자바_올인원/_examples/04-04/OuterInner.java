/**
 * 04-04 🔬 — javac는 오래전부터 super() 전에 필드를 채워 왔다
 *   javac -d out OuterInner.java && javap -c -p -cp out 'OuterInner$Inner'
 *   → putfield this$0 이 invokespecial Object."<init>" 보다 먼저 나와요
 */
class OuterInner {
    int v = 1;
    class Inner {
        int get() { return v; }      // 바깥 객체를 쓰니 this$0 필드가 생겨요
    }
}
