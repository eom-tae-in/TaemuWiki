package mini.autoconfig;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;
import javax.sql.DataSource;

/** 연습용 DataSource: 드라이버 클래스를 '이름'으로만 알아요(진짜 연결은 만들지 않아요). */
public class SimpleDataSource implements DataSource {
    private final String url;
    private final String driverClassName;

    public SimpleDataSource(String url, String driverClassName) {
        this.url = url;
        this.driverClassName = driverClassName;
    }

    public String url() { return url; }
    public String driverClassName() { return driverClassName; }
    @Override public String toString() { return "SimpleDataSource[" + url + ", " + driverClassName + "]"; }

    @Override public Connection getConnection() throws SQLException { throw new SQLFeatureNotSupportedException("연습용이에요"); }
    @Override public Connection getConnection(String u, String p) throws SQLException { return getConnection(); }
    @Override public PrintWriter getLogWriter() { return null; }
    @Override public void setLogWriter(PrintWriter out) { }
    @Override public void setLoginTimeout(int seconds) { }
    @Override public int getLoginTimeout() { return 0; }
    @Override public Logger getParentLogger() throws SQLFeatureNotSupportedException { throw new SQLFeatureNotSupportedException(); }
    @Override public <T> T unwrap(Class<T> iface) throws SQLException { throw new SQLException("not a wrapper"); }
    @Override public boolean isWrapperFor(Class<?> iface) { return false; }
}
