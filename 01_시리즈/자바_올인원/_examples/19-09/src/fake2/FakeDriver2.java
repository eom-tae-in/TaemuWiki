package fake2;

import java.sql.*;
import java.util.Properties;
import java.util.logging.Logger;

/** 자식 로더에 있는 드라이버 — 등록은 되지만 호출자 로더에서 안 보여요 */
public class FakeDriver2 implements Driver {
    static {
        try { DriverManager.registerDriver(new FakeDriver2()); System.out.println("   (FakeDriver2 정적 초기화 → registerDriver)"); }
        catch (SQLException e) { throw new ExceptionInInitializerError(e); }
    }
    public Connection connect(String url, Properties info) { return null; }
    public boolean acceptsURL(String url) { return url.startsWith("jdbc:fake2:"); }
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) { return new DriverPropertyInfo[0]; }
    public int getMajorVersion() { return 1; }
    public int getMinorVersion() { return 0; }
    public boolean jdbcCompliant() { return false; }
    public Logger getParentLogger() { return Logger.getGlobal(); }
}
