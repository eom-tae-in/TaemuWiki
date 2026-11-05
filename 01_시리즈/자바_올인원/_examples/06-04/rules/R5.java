// "선언되지 않은" checked 예외는 catch할 수도 없어요 (실제로 날아오더라도) → Sneaky.java 참고
import java.io.*;
class R5 {
    static void looksSafe() {}
    void t() {
        try { looksSafe(); }
        catch (IOException e) {}
    }
}
