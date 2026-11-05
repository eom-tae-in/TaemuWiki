import org.eclipse.aether.util.version.GenericVersionScheme;
import org.eclipse.aether.version.*;
import java.util.*;

// 실행: java -cp "$MAVEN_HOME/lib/*" Quiz.java   (Maven이 버전을 비교하는 규칙 그대로)
public class Quiz {
    public static void main(String[] args) throws Exception {
        GenericVersionScheme s = new GenericVersionScheme();
        List<Version> vs = new ArrayList<>();
        for (String v : List.of("1.10", "1.9", "1.10-rc1", "1.10.0", "1.10-SNAPSHOT", "1.9.1")) vs.add(s.parseVersion(v));
        Collections.sort(vs);
        System.out.println(vs);
        VersionRange r = s.parseVersionRange("[1.0,1.10)");
        System.out.println(vs.stream().filter(r::containsVersion).toList());
        Version a = s.parseVersion("1.10"), b = s.parseVersion("1.10.0");
        System.out.println(a.compareTo(b) == 0);
    }
}
