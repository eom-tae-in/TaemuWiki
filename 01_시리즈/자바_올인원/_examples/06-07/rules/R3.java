// multi-catch 변수는 공통 부모 타입: 한쪽에만 있는 메서드는 못 불러요
import java.io.*;
import java.sql.*;
class R3 {
    void load() throws IOException, SQLException {}
    void t() {
        try { load(); }
        catch (IOException | SQLException e) { System.out.println(e.getSQLState()); }
    }
}
