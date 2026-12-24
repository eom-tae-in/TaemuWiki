import java.sql.DriverManager;
import java.util.stream.Collectors;

/** 19-09: fat JAR로 묶은 뒤 DriverManager가 찾은 드라이버를 모두 찍어요 */
public class Drivers {
    public static void main(String[] args) throws Exception {
        try (var in = Drivers.class.getResourceAsStream("/META-INF/services/java.sql.Driver")) {
            System.out.println("서비스 파일: " + new String(in.readAllBytes()).lines().map(String::strip).filter(l -> !l.isEmpty()).toList());
        }
        System.out.println("찾은 드라이버: " + DriverManager.drivers().map(d -> d.getClass().getName()).collect(Collectors.joining(", ")));
        for (String url : new String[]{"jdbc:postgresql://127.0.0.1:1/x", "jdbc:mysql://127.0.0.1:1/x"}) {
            try { DriverManager.getConnection(url, "u", "p"); }
            catch (java.sql.SQLException e) { System.out.println(url + " → " + e.getMessage().lines().findFirst().orElse("")); }
        }
    }
}
