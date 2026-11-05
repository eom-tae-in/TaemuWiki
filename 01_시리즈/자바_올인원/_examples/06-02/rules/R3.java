// 부모 타입을 먼저 잡으면 자식 catch는 절대 실행될 수 없어요
import java.io.*;
class R3 {
    void t() {
        try { new FileReader("x").close(); }
        catch (IOException e) {}
        catch (FileNotFoundException e) {}
    }
}
