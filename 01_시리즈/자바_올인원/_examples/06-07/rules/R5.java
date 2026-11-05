// 비교: 정밀한 재던지기가 없다면(=JDK 6) throws Exception이 필요했을 코드 — JDK 7+에선 OK
import java.io.*;
class R5 {
    void load() throws IOException {}
    void t() throws IOException {
        try { load(); }
        catch (Exception e) { throw e; }
    }
}
