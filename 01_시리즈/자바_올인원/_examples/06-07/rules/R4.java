// 정밀한 재던지기는 catch 변수를 바꾸지 않을 때만: 재대입하면 Exception으로 취급
import java.io.*;
class R4 {
    void load() throws IOException {}
    void t() throws IOException {
        try { load(); }
        catch (Exception e) {
            e = new IOException("바꿈");
            throw e;
        }
    }
}
