package fake;

import java.lang.reflect.Proxy;
import java.sql.*;
import java.util.Properties;
import java.util.logging.Logger;

/** 진짜 JDBC 드라이버처럼 정적 초기화에서 자신을 등록하는 가짜 드라이버. 연결은 19-05의 동적 프록시로 흉내 */
public class FakeDriver implements Driver {
    static {
        try { DriverManager.registerDriver(new FakeDriver()); System.out.println("   (FakeDriver 정적 초기화 → registerDriver)"); }
        catch (SQLException e) { throw new ExceptionInInitializerError(e); }
    }
    public Connection connect(String url, Properties info) {
        if (!acceptsURL(url)) return null;                         // 내 URL이 아니면 null — 다음 드라이버에게
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] { Connection.class },
                (p, m, a) -> switch (m.getName()) {
                    case "toString" -> "FakeConnection[" + url + "]";
                    case "isValid" -> true;
                    case "close" -> null;
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> throw new SQLFeatureNotSupportedException(m.getName());
                });
    }
    public boolean acceptsURL(String url) { return url.startsWith("jdbc:fake:"); }
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) { return new DriverPropertyInfo[0]; }
    public int getMajorVersion() { return 1; }
    public int getMinorVersion() { return 0; }
    public boolean jdbcCompliant() { return false; }
    public Logger getParentLogger() { return Logger.getGlobal(); }
}
