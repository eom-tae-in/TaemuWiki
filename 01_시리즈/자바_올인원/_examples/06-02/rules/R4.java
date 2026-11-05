// 던질 수 없는 checked 예외를 잡으려 하면 (try 안에서 IOException이 날 수 없음)
import java.io.*;
class R4 {
    void t() {
        try { System.out.println("hi"); }
        catch (IOException e) {}
    }
}
