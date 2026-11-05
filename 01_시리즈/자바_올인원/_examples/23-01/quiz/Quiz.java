import java.lang.reflect.Proxy;
import java.sql.*;
import java.util.*;
import java.util.logging.Logger;

public class Quiz {
    static final List<String> asked = new ArrayList<>();

    static class FakeDriver implements Driver {
        final String name, prefix;
        FakeDriver(String name, String prefix) { this.name = name; this.prefix = prefix; }
        public boolean acceptsURL(String url) { return url.startsWith(prefix); }
        public Connection connect(String url, Properties info) {
            asked.add(name);
            if (!acceptsURL(url)) return null;
            return (Connection) Proxy.newProxyInstance(Quiz.class.getClassLoader(), new Class<?>[] { Connection.class },
                    (p, m, a) -> m.getName().equals("toString") ? name + " 연결" : null);
        }
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) { return new DriverPropertyInfo[0]; }
        public int getMajorVersion() { return 1; }
        public int getMinorVersion() { return 0; }
        public boolean jdbcCompliant() { return false; }
        public Logger getParentLogger() { return null; }
    }

    public static void main(String[] args) throws Exception {
        DriverManager.registerDriver(new FakeDriver("A", "jdbc:x:"));
        DriverManager.registerDriver(new FakeDriver("B", "jdbc:x:y:"));

        Connection c = DriverManager.getConnection("jdbc:x:y:shop");
        System.out.println(c + " " + asked);

        asked.clear();
        try {
            DriverManager.getConnection("jdbc:z:shop");
        } catch (SQLException e) {
            System.out.println(e.getSQLState() + " " + asked);
        }

        Driver d = DriverManager.getDriver("jdbc:x:y:shop");
        System.out.println(((FakeDriver) d).name + " " + Collections.list(DriverManager.getDrivers()).size());
    }
}
