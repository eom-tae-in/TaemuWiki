// multi-catch의 대안끼리 상속 관계면 안 돼요 (넓은 쪽 하나로 충분하니까)
import java.io.*;
class R1 {
    void t() {
        try { new FileReader("x").close(); }
        catch (FileNotFoundException | IOException e) {}
    }
}
